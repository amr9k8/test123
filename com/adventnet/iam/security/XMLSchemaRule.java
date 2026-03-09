package com.adventnet.iam.security;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import org.apache.xerces.impl.Constants;
import org.apache.xerces.impl.xs.XSLoaderImpl;
import org.apache.xerces.xs.XSAnnotation;
import org.apache.xerces.xs.XSAttributeDeclaration;
import org.apache.xerces.xs.XSAttributeUse;
import org.apache.xerces.xs.XSComplexTypeDefinition;
import org.apache.xerces.xs.XSElementDeclaration;
import org.apache.xerces.xs.XSModel;
import org.apache.xerces.xs.XSModelGroup;
import org.apache.xerces.xs.XSNamedMap;
import org.apache.xerces.xs.XSObjectList;
import org.apache.xerces.xs.XSParticle;
import org.apache.xerces.xs.XSTerm;
import org.apache.xerces.xs.XSTypeDefinition;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class XMLSchemaRule {
   private String name;
   private String schemaFile;
   private Schema schemaObj;
   private Map<String, XSDElementRule> xssOrJsonTypeElementsMap = new HashMap<>();
   private static final Logger LOGGER = Logger.getLogger(XMLSchemaRule.class.getName());
   private static final int MAX_RECURSION = 10;

   public XMLSchemaRule(Element element) {
      this.setName(SecurityUtil.getValidValue(element.getAttribute("name"), null));
      String schemaFile = element.getAttribute("schema-file");
      if (!SecurityUtil.isValid(schemaFile)) {
         throw new RuntimeException("schema-file attribute value is empty/invalid in xml-schema rule : '" + this.name + "'");
      } else {
         SecurityFilterProperties.validateFileName(schemaFile, "schema", "xsd");
         this.schemaFile = schemaFile;
      }
   }

   void initialiseXMLSchema(SecurityFilterProperties filterProps) {
      String xsdFile = SecurityUtil.getSecurityConfigurationDir() + File.separator + this.schemaFile;
      boolean enabledXMLSchemaVersion11 = filterProps.isEnabledXMLSchemaVersion11();
      this.schemaObj = parseXMLSchema(new File(xsdFile), enabledXMLSchemaVersion11, filterProps.isEnabledXSD11CTAFullXpathChecking());
      XSNamedMap xsMap = getElementDeclarationsAsMap(xsdFile, enabledXMLSchemaVersion11);
      if (xsMap.getLength() != 0) {
         if (xsMap.getLength() > 1) {
            throw new RuntimeException("More than one root element is not allowed in xsd :'" + xsdFile + "' in xml-schema rule : '" + this.name + "'");
         } else {
            XSElementDeclaration elementDecl = (XSElementDeclaration)xsMap.item(0);
            int recursionCount = 0;
            processElementDecl(elementDecl, this.xssOrJsonTypeElementsMap, recursionCount);
         }
      }
   }

   private static Schema parseXMLSchema(File xsdFile, boolean xmlSchemaVersion11, boolean ctaFullXPathChecking) {
      try {
         SchemaFactory schemaFactory = xmlSchemaVersion11 ? SecurityUtil.createXMLSchema11Factory(ctaFullXPathChecking) : SecurityUtil.createXMLSchemaFactory();
         return schemaFactory.newSchema(xsdFile);
      } catch (Exception var4) {
         LOGGER.log(
            Level.SEVERE,
            "Error while parsing xml schema : {0} , enabledXmlSchemaVersion1.1 : \"{1}\",  ctaFullXPathChecking : \"{2}\" and Exception Message : \"{3}\"",
            new Object[]{xsdFile.getPath(), xmlSchemaVersion11, ctaFullXPathChecking, var4.getMessage()}
         );
         throw new RuntimeException("INVALID_SCHEMA");
      }
   }

   private static XSNamedMap getElementDeclarationsAsMap(String xsdFile, boolean xmlSchemaVersion11) {
      LOGGER.log(Level.FINE, "Parsing schema file :: {0}", new Object[]{xsdFile});
      XSLoaderImpl xsLoader = new XSLoaderImpl();
      if (xmlSchemaVersion11) {
         xsLoader.setParameter("http://apache.org/xml/properties/validation/schema/version", Constants.W3C_XML_SCHEMA11_NS_URI);
      }

      XSModel xsModel = xsLoader.loadURI(xsdFile);
      return xsModel.getComponents((short)2);
   }

   static void initialiseXMLSchema(SecurityFilterProperties filterProps, File schemaFile) {
      boolean enabledXMLSchemaVersion11 = filterProps.isEnabledXMLSchemaVersion11();
      Schema schemaObj = parseXMLSchema(schemaFile, enabledXMLSchemaVersion11, filterProps.isEnabledXSD11CTAFullXpathChecking());
      XSNamedMap xsMap = getElementDeclarationsAsMap(schemaFile.getAbsolutePath(), enabledXMLSchemaVersion11);

      for (int i = 0; i < xsMap.getLength(); i++) {
         XSElementDeclaration elementDecl = (XSElementDeclaration)xsMap.item(i);
         LOGGER.log(Level.FINE, "Element name ::" + elementDecl.getName());
         Map<String, XSDElementRule> elementRuleMap = new HashMap<>();
         int recursionCount = 0;
         processElementDecl(elementDecl, elementRuleMap, recursionCount);
         String rootElement = elementDecl.getName();
         filterProps.addXMLSchema(rootElement, schemaObj);
         filterProps.addXMLSchemaFilterElements(rootElement, elementRuleMap.values());
      }
   }

   static void processElementDecl(XSElementDeclaration elementDecl, Map<String, XSDElementRule> elementRuleMap, int recursionCount) {
      XSTypeDefinition elementType = elementDecl.getTypeDefinition();
      switch (elementType.getTypeCategory()) {
         case 15:
            XSComplexTypeDefinition complexType = (XSComplexTypeDefinition)elementType;
            List<XSDElementRule> attributeRulesList = processAttributeDeclaration(complexType);
            switch (complexType.getContentType()) {
               case 0:
                  if (attributeRulesList.size() > 0) {
                     XSDElementRule elemRule = new XSDElementRule(elementDecl.getName());
                     elemRule.setAttributeRules(attributeRulesList);
                     addElementRule(elemRule, elementRuleMap);
                  }

                  int var13 = false;
                  return;
               case 1:
                  String datatype = complexType.getSimpleType().getName();
                  XSDElementRule elementRule = null;
                  if (isXssOrJsonType(datatype)) {
                     elementRule = getXSDElementRule(elementDecl, datatype);
                  } else if (attributeRulesList.size() > 0) {
                     elementRule = new XSDElementRule(elementDecl.getName());
                  }

                  if (elementRule != null) {
                     elementRule.setAttributeRules(attributeRulesList);
                     addElementRule(elementRule, elementRuleMap);
                  }

                  int var12 = false;
                  return;
               case 2:
                  if (++recursionCount > 10) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Detected maximum recursive elements. Element :: {0}, Recursion Count :: {1}",
                        new Object[]{elementDecl.getName(), recursionCount}
                     );
                  } else {
                     if (attributeRulesList.size() > 0) {
                        XSDElementRule elemRule = new XSDElementRule(elementDecl.getName());
                        elemRule.setAttributeRules(attributeRulesList);
                        addElementRule(elemRule, elementRuleMap);
                     }

                     processXSParticle(complexType.getParticle(), elementRuleMap, recursionCount);
                  }

                  return;
               case 3:
                  throw new RuntimeException("Complex Type with mixed content 'mixed=\"true\"' not supported in xml schema");
               default:
                  return;
            }
         case 16:
            String type = elementType.getName() == null ? elementType.getBaseType().getName() : elementType.getName();
            if (isXssOrJsonType(type)) {
               XSDElementRule elementRulex = getXSDElementRule(elementDecl, type);
               addElementRule(elementRulex, elementRuleMap);
            }

            int var10 = false;
      }
   }

   private static void processXSParticle(XSParticle xsParticle, Map<String, XSDElementRule> elementRuleMap, int recursionCount) {
      XSTerm xsTerm = xsParticle.getTerm();
      switch (xsTerm.getType()) {
         case 2:
            processElementDecl((XSElementDeclaration)xsTerm, elementRuleMap, recursionCount);
            break;
         case 7:
            XSModelGroup xsGroup = (XSModelGroup)xsTerm;
            XSObjectList xsParticleList = xsGroup.getParticles();

            for (int i = 0; i < xsParticleList.getLength(); i++) {
               processXSParticle((XSParticle)xsParticleList.item(i), elementRuleMap, recursionCount);
            }
      }
   }

   private static List<XSDElementRule> processAttributeDeclaration(XSComplexTypeDefinition complexType) {
      List<XSDElementRule> attributeRulesList = new ArrayList<>();
      XSObjectList xsAttributeList = complexType.getAttributeUses();

      for (int i = 0; i < xsAttributeList.getLength(); i++) {
         XSAttributeUse xsAttribute = (XSAttributeUse)xsAttributeList.item(i);
         XSAttributeDeclaration attributeDecl = xsAttribute.getAttrDeclaration();
         String type = attributeDecl.getTypeDefinition().getName();
         if (isXssOrJsonType(type)) {
            XSDElementRule attributeRule = new XSDElementRule(attributeDecl.getName(), type);
            String annotationStr = getAnnotationString(attributeDecl.getAnnotations());
            if (annotationStr != null && annotationStr.indexOf("zs:template=") > 0) {
               String templateName = getJsonTemplateName(annotationStr);
               attributeRule.setTemplate(templateName);
            }

            attributeRule.validateConfiguration();
            attributeRulesList.add(attributeRule);
         }
      }

      return attributeRulesList;
   }

   private static boolean isXssOrJsonType(String type) {
      return type != null
         && (
            "throwerror".equals(type)
               || type.indexOf("htmlfilter") != -1
               || type.indexOf("antisamyfilter") != -1
               || "JSONObject".equals(type)
               || "JSONArray".equals(type)
         );
   }

   private static void addElementRule(XSDElementRule elementRule, Map<String, XSDElementRule> elementRuleMap) {
      if (!elementRuleMap.containsKey(elementRule.getName())) {
         elementRuleMap.put(elementRule.getName(), elementRule);
      } else {
         LOGGER.log(Level.SEVERE, "Element Name '" + elementRule.getName() + "' already defined in schema");
      }
   }

   private static XSDElementRule getXSDElementRule(XSElementDeclaration elementDecl, String type) {
      XSDElementRule elementRule = new XSDElementRule(elementDecl.getName(), type);
      String annotation = getAnnotationString(elementDecl.getAnnotations());
      if (annotation != null && annotation.indexOf("zs:template") > 0) {
         String templateName = getJsonTemplateName(annotation);
         elementRule.setTemplate(templateName);
      }

      if (annotation != null && annotation.contains("zs:filterCDATA=\"true\"")) {
         elementRule.setIsApplyFilterToCDATA(true);
      }

      elementRule.validateConfiguration();
      return elementRule;
   }

   private static String getAnnotationString(XSObjectList annotations) {
      if (annotations.size() > 0) {
         XSAnnotation annotation = (XSAnnotation)annotations.get(0);
         return annotation.getAnnotationString();
      } else {
         return null;
      }
   }

   private static String getJsonTemplateName(String annotationStr) {
      Document document = null;

      try {
         document = SecurityUtil.getDocumentBuilder().parse(new ByteArrayInputStream(annotationStr.getBytes()));
      } catch (Exception var3) {
         throw new RuntimeException("Unable to parse Annotation String ::" + annotationStr);
      }

      Element element = document.getDocumentElement();
      return element.getAttribute("zs:template");
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getSchemaFile() {
      return this.schemaFile;
   }

   public void setSchemaFile(String schemaFile) {
      this.schemaFile = schemaFile;
   }

   public Schema getSchemaObj() {
      return this.schemaObj;
   }

   public void setSchemaObj(Schema schemaObj) {
      this.schemaObj = schemaObj;
   }

   public Collection<XSDElementRule> getXssOrJsonTypeElementRules() {
      return this.xssOrJsonTypeElementsMap.values();
   }

   @Override
   public String toString() {
      return "XMLSchemaRule :: schemaName : \"" + this.name + "\" schemaFile : \"" + this.schemaFile;
   }
}
