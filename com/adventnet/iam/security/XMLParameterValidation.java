package com.adventnet.iam.security;

import com.adventnet.iam.xss.XSSUtil;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collection;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import javax.xml.validation.Validator;
import org.json.JSONException;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXParseException;

public class XMLParameterValidation {
   private static final Logger LOGGER = Logger.getLogger(XMLParameterValidation.class.getName());
   private String xmlString;
   private String xmlSchemaName;
   private String contextName;
   private boolean allowInlineEntityExpansion = false;
   private static final String CLEARTEXT_PATTERN_NAME = "cleartextpattern";

   public XMLParameterValidation(String contextName, String xmlString) {
      this.contextName = contextName;
      this.xmlString = xmlString;
   }

   public XMLParameterValidation(String contextName, String xmlString, boolean allowInlineEntityExpansion) {
      this(contextName, xmlString);
      this.allowInlineEntityExpansion = allowInlineEntityExpansion;
   }

   public XMLParameterValidation(String contextName, String xmlString, boolean allowInlineEntityExpansion, String xmlSchemaName) {
      this.contextName = contextName;
      this.xmlString = xmlString;
      this.allowInlineEntityExpansion = allowInlineEntityExpansion;
      this.xmlSchemaName = xmlSchemaName;
   }

   public Element validateXML() {
      Properties properties = new Properties();
      properties.put("http://xml.org/sax/features/namespaces", true);
      properties.put("http://apache.org/xml/features/include-comments", false);
      Document xmlDocument = null;

      try {
         xmlDocument = SecurityUtil.createDocumentBuilder(this.allowInlineEntityExpansion, false, properties)
            .parse(new ByteArrayInputStream(this.xmlString.getBytes()));
      } catch (SAXParseException var4) {
         LOGGER.log(
            Level.SEVERE,
            "Exception occurred while parsing XML . Exception Message :\"{0}\" Line Number: \"{1}\" Column Number: \"{2}\"",
            new Object[]{var4.getMessage(), var4.getLineNumber(), var4.getColumnNumber()}
         );
         throw new IAMSecurityException("UNABLE_TO_PARSE_DOCUMENT", var4.getMessage(), var4.getLineNumber(), var4.getColumnNumber());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while parsing XML . Exception Message :\"{0}\"", var5.getMessage());
         throw new IAMSecurityException("UNABLE_TO_PARSE_DOCUMENT");
      }

      this.xmlSchemaValidation(xmlDocument);
      return xmlDocument.getDocumentElement();
   }

   private void xmlSchemaValidation(Document xmlDocument) {
      Schema schemaObj;
      Collection<XSDElementRule> xssOrJsonTypeElementRules;
      if (this.xmlSchemaName != null) {
         XMLSchemaRule xmlSchemaRule = SecurityFilterProperties.getInstance(this.contextName).getXMLSchemaRule(this.xmlSchemaName);
         if (xmlSchemaRule == null) {
            LOGGER.log(Level.SEVERE, "XML schema rule not defined for xml-schema name : \"{0}\"", this.xmlSchemaName);
            throw new IAMSecurityException("XML_SCHEMA_RULE_NOT_DEFINED");
         }

         schemaObj = xmlSchemaRule.getSchemaObj();
         xssOrJsonTypeElementRules = xmlSchemaRule.getXssOrJsonTypeElementRules();
      } else {
         String rootElem = xmlDocument.getDocumentElement().getNodeName();
         SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(this.contextName);
         schemaObj = filterProps.getXMLSchema(rootElem);
         if (schemaObj == null) {
            LOGGER.log(Level.SEVERE, "Schema not defined for the XML has root \"{0}\"", rootElem);
            throw new IAMSecurityException("SCHEMA_NOT_DEFINED");
         }

         xssOrJsonTypeElementRules = filterProps.getXMLSchemaFilterElements(rootElem);
      }

      try {
         Validator validator = schemaObj.newValidator();
         validator.validate(new DOMSource(xmlDocument));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Improper XML parameter passed. Exception Message: {0}", var6.getMessage());
         throw new IAMSecurityException("XML_VALIDATION_ERROR");
      }

      this.validateFilterElementsAndAttributes(xmlDocument, xssOrJsonTypeElementRules);
   }

   private void validateFilterElementsAndAttributes(Document xmlDocument, Collection<XSDElementRule> xssOrJsonTypeElementRules) {
      if (xssOrJsonTypeElementRules != null) {
         for (XSDElementRule elementRule : xssOrJsonTypeElementRules) {
            NodeList xmlElementNodeList = xmlDocument.getElementsByTagName(elementRule.getName());

            for (int i = 0; i < xmlElementNodeList.getLength(); i++) {
               Node xmlNode = xmlElementNodeList.item(i);
               if (xmlNode.getNodeType() == 1) {
                  if (elementRule.getType() != null) {
                     this.validateElementValue(xmlNode, elementRule);
                  }

                  if (elementRule.getAttributeRules() != null && xmlNode.hasAttributes()) {
                     Element xmlElement = (Element)xmlNode;

                     for (XSDElementRule attributeRule : elementRule.getAttributeRules()) {
                        String attributeName = attributeRule.getName();
                        if (xmlElement.hasAttribute(attributeName)) {
                           String resultAttributeValue = this.validateContent(attributeName, xmlElement.getAttribute(attributeName), attributeRule);
                           xmlElement.setAttribute(attributeName, resultAttributeValue);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void validateElementValue(Node xmlNode, XSDElementRule elementRule) {
      if (xmlNode.hasChildNodes()) {
         NodeList childNodes = xmlNode.getChildNodes();
         if (childNodes != null) {
            String nodeName = xmlNode.getNodeName();

            for (int i = 0; i < childNodes.getLength(); i++) {
               Node childNode = childNodes.item(i);
               if (childNode.getNodeType() == 4) {
                  String value = ((CDATASection)childNode).getData();
                  if (elementRule.getIsApplyFilterToCDATA()) {
                     String result = this.validateContent(nodeName, value, elementRule);
                     childNode.setTextContent(result);
                  } else if (SecurityUtil.detectXSS(value)) {
                     if ("throwerror".equals(elementRule.getType())) {
                        throw new IAMSecurityException("XSS_DETECTED");
                     }

                     LOGGER.log(Level.FINE, "XSS Detected in CDATA. CDATA Content is removed");
                     xmlNode.removeChild(childNode);
                  }
               }

               if (childNode.getNodeType() == 3) {
                  String result = this.validateContent(nodeName, childNode.getTextContent(), elementRule);
                  childNode.setTextContent(result);
               }
            }
         }
      }
   }

   private String validateContent(String name, String value, XSDElementRule elementRule) {
      String type = elementRule.getType();
      if (!"JSONObject".equals(type) && !"JSONArray".equals(type)) {
         SecurityFilterProperties secFilterProps = SecurityFilterProperties.getInstance(this.contextName);
         if (checkForClearTextPattern(this.contextName, value)) {
            LOGGER.log(Level.FINE, "XSS DETECT/FILTERING NOT NEEDED AS CLEARTEXT  PARAM : {0} ", name);
            return value;
         } else if (!secFilterProps.isXSSPatternDetectEnabled() || !"throwerror".equalsIgnoreCase(type) && !"throw".equals(type)) {
            XSSUtil xssUtil = secFilterProps.getXSSUtil(type);
            if (xssUtil == null) {
               LOGGER.log(
                  Level.SEVERE,
                  "Invalid XSS filter configuation - XML Parameter validation :: XML Element/Attribute Name : {0} , XSSPatternName : {1}",
                  new Object[]{name, type}
               );
               throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
            } else {
               return secFilterProps.isXSSPatternDetectEnabled()
                     && !xssUtil.balanceHtmlTags()
                     && !secFilterProps.isXSSPatternDetectForFilterDisabled()
                     && !SecurityUtil.detectXSS(value, secFilterProps.isEnableXSSTimeoutMatcher())
                  ? value
                  : SecurityUtil.filterXSS(this.contextName, value, type, null);
            }
         } else if (SecurityUtil.detectXSS(value, secFilterProps.isEnableXSSTimeoutMatcher())) {
            LOGGER.log(Level.FINE, "XSS DETECTED  PARAM_NAME : {0}", new Object[]{name});
            throw new IAMSecurityException("XSS_DETECTED");
         } else {
            return value;
         }
      } else {
         try {
            return "JSONObject".equals(type)
               ? JSONTemplateRule.validateJSONObject(name, value, elementRule.getTemplate()).toString()
               : JSONTemplateRule.validateJSONArray(name, value, elementRule.getTemplate()).toString();
         } catch (IOException | JSONException var7) {
            LOGGER.log(
               Level.SEVERE,
               "JSON parse error - XML Parameter Validation :: XML Element/Attribute Name : {0}, type : {1}",
               new Object[]{name, elementRule.getType()}
            );
            throw new IAMSecurityException("JSON_PARSE_ERROR");
         }
      }
   }

   private static boolean checkForClearTextPattern(String contextName, String value) {
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(contextName);
      RegexRule regexRule = filterConfig.getRegexRule("cleartextpattern");
      if (regexRule == null) {
         LOGGER.log(Level.SEVERE, "Pattern is not defined for the regex : {0}.", "cleartextpattern");
         throw new IAMSecurityException("PATTERN_NOT_DEFINED");
      } else {
         return SecurityUtil.matchPattern(value, regexRule);
      }
   }
}
