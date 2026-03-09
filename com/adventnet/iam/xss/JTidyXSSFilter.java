package com.adventnet.iam.xss;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.waf.util.StringUtil;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.tidy.Tidy;

public class JTidyXSSFilter extends XSSFilter {
   public static final Logger LOGGER = Logger.getLogger(JTidyXSSFilter.class.getName());
   private Tidy tidyParse = null;

   @Override
   void SET_ALTERED() {
      if (!this.altered) {
         this.altered = true;
         if (this.xssFilterConfig.xssDetectThrowError) {
            throw new IAMSecurityException("XSS_DETECTED");
         }
      }
   }

   @Override
   public String filterXSS(String domain, String value, String encoding) {
      if (this.xssFilterConfig == null) {
         this.logger.log(Level.SEVERE, "No XSS Filter Configuration for - {0}", XSSUtil.getLogString(value));
         return value;
      } else {
         return this.filterOrBalanceHtmlContent(domain, value, true);
      }
   }

   @Override
   void init(Properties prop, XSSFilterConfiguration xssFilterConfig) {
      this.tidyParse = new Tidy();
      this.tidyParse.setTidyMark(false);
      this.tidyParse.setXHTML(false);
      this.tidyParse.setTrimEmptyElements(false);
      this.tidyParse.setPrintBodyOnly(false);
      this.tidyParse.setDocType("omit");
      this.tidyParse.setForceOutput(true);
      this.tidyParse.setXmlPIs(false);
      this.tidyParse.setShowWarnings(true);
      this.tidyParse.setQuiet(true);
      this.tidyParse.setInputEncoding("UTF-8");
      JTidyErrorWriter jerrWriter = new JTidyErrorWriter(System.err, true, this, prop.getProperty("jtidy-critical-parser-errorcodes"));
      this.tidyParse.setMessageListener(jerrWriter);
      this.tidyParse.setErrout(jerrWriter);
      super.init(prop, xssFilterConfig);
   }

   public String checkAndReplaceTags(String value, String response) {
      if (value != null) {
         value = StringUtil.toLowerCase(value);

         for (JTidyXSSFilter.TAGS tag : JTidyXSSFilter.TAGS.values()) {
            if (!value.contains(tag.startTag())) {
               response = response.contains(tag.startTag()) ? response.replaceAll(tag.startTag(), "") : response;
               response = response.contains(tag.endTag()) ? response.replaceAll(tag.endTag(), "") : response;
            }
         }

         return response.trim();
      } else {
         return null;
      }
   }

   public String filterOrBalanceHtmlContent(String domain, String value, boolean isFilter) {
      try {
         Document document = this.tidyParse.parseDOM(new ByteArrayInputStream(value.getBytes()), new ByteArrayOutputStream());
         if (document != null) {
            if (isFilter) {
               this.removeNode(document, (short)7);
               this.parseContentAndFilterXSS(XSSUtil.isEnableTrustedDomainScriptTags() ? domain : null, document);
            }

            ByteArrayOutputStream responseOut = new ByteArrayOutputStream();
            this.tidyParse.pprint(document, responseOut);
            String response = this.checkAndReplaceTags(value, responseOut.toString());
            LOGGER.log(Level.FINE, "The filtered String is {0}", response);
            return response;
         }
      } catch (Exception var7) {
         if (var7.getClass().getSimpleName().equals("IAMSecurityException")) {
            IAMSecurityException ise = (IAMSecurityException)var7;
            if (ise.getErrorCode().equals("XSS_DETECTED")) {
               throw ise;
            }
         }

         LOGGER.log(Level.WARNING, "Exception at JTidyXSSFilter - {0}", new Object[]{var7.getMessage()});
      }

      return null;
   }

   public void removeNode(Node node, short removeNodeType) {
      if (node.hasChildNodes()) {
         Node[] lc = convertNodeListToArray(node.getChildNodes());

         for (int i = 0; i < lc.length; i++) {
            Node chnode = lc[i];
            if (chnode.getNodeType() == removeNodeType) {
               String nodeValue = chnode.getNodeValue();
               node.removeChild(chnode);
               this.ELEMENT_REMOVED(nodeValue);
               LOGGER.log(Level.FINE, "Removing Porcessing Instruction Node - {0} ", new Object[]{nodeValue});
            } else if (chnode.hasChildNodes()) {
               this.removeNode(chnode, removeNodeType);
            }
         }
      }
   }

   public static Node[] convertNodeListToArray(NodeList list) {
      int length = list.getLength();
      Node[] copy = new Node[length];

      for (int n = 0; n < length; n++) {
         copy[n] = list.item(n);
      }

      return copy;
   }

   public void parseContentAndFilterXSS(String domain, Node parentNode) {
      Node[] lc = convertNodeListToArray(parentNode.getChildNodes());

      for (int k = 0; k < lc.length; k++) {
         Node node = lc[k];
         LOGGER.log(Level.FINE, "Child Node - {0}  Value - {1}  Type - {2} ", new Object[]{node.getNodeName(), node.getNodeValue(), node.getNodeType()});
         if (node != null) {
            String content = node.getNodeValue();
            boolean isEntered = false;
            if (content != null) {
               short type = node.getNodeType();
               String value = content;
               if (type == 3) {
                  isEntered = true;
                  value = node.getParentNode().getNodeName().equalsIgnoreCase("style") && this.cssUtil != null
                     ? this.cssUtil.cleanStyleSheet(content)
                     : content;
                  if (value == null) {
                     LOGGER.log(Level.FINE, "Removing style Element");
                     parentNode.removeChild(node);
                     this.ELEMENT_REMOVED("style");
                     continue;
                  }
               }

               if (type != 8 && type != 4) {
                  boolean isXss = this.xssFilterConfig.getRemoveElementValue(value);
                  if (isXss) {
                     value = "";
                  }
               } else {
                  isEntered = true;
                  boolean removeContent = type == 8 ? this.xssFilterConfig.removeComments : this.xssFilterConfig.removeCData;
                  if (removeContent || XSSUtil.detect(value, false)) {
                     LOGGER.log(Level.FINE, "Removing Content.");
                     parentNode.removeChild(node);
                     this.ELEMENT_REMOVED(node.getNodeName());
                     continue;
                  }
               }

               if (!content.equals(value)) {
                  LOGGER.log(Level.FINE, "Altering Element - {0} value - {1}  ", new Object[]{node.getNodeName(), value});
                  this.SET_ALTERED();
                  node.setNodeValue(value);
               }
            }

            if (!isEntered && node.getNodeName() != null) {
               String elementName = StringUtil.toLowerCase(node.getNodeName());
               if ("script".equalsIgnoreCase(elementName) && domain != null) {
                  String srcValue = ((Element)node).getAttribute("src");
                  if (this.xssFilterConfig.isAllowedScript(domain, srcValue)) {
                     continue;
                  }
               }

               XSSFilterConfiguration.AttributeValue insertAttrValue = this.xssFilterConfig.getInsertAttribute(elementName);
               if (insertAttrValue != null) {
                  LOGGER.log(
                     Level.FINE,
                     "Inserted Attribute Element - {0}  Attribute - {1}  AttributeValue - {2} ",
                     new Object[]{node.getNodeName(), insertAttrValue.name, insertAttrValue.value}
                  );
                  ((Element)node).setAttribute(insertAttrValue.name, insertAttrValue.value);
                  this.SET_ALTERED();
               }

               if (this.xssFilterConfig.isRemoveElement(elementName)) {
                  LOGGER.log(Level.FINE, "From removeElementNames: Removing Element - {0}  ", elementName);
                  parentNode.removeChild(node);
                  this.ELEMENT_REMOVED(elementName);
                  continue;
               }

               if (node.hasAttributes()) {
                  NamedNodeMap attributes = node.getAttributes();

                  for (int i = 0; i < attributes.getLength(); i++) {
                     Node attribute = attributes.item(i);
                     String attrname = StringUtil.toLowerCase(attribute.getNodeName());
                     String attrvalue = StringUtil.toLowerCase(attribute.getNodeValue());
                     int removeType = this.xssFilterConfig.removeXSSElementOrAttribute(elementName, attrname, attrvalue);
                     if (removeType == 2) {
                        LOGGER.log(
                           Level.FINE,
                           "Removing Attribute: Element - {0}  Attribute - {1}  AttributeValue - {2} ",
                           new Object[]{elementName, attrname, attrvalue}
                        );
                        ((Element)node).removeAttribute(attrname);
                        this.SET_ALTERED();
                     } else {
                        if (removeType == 1) {
                           LOGGER.log(Level.FINE, "Removing Element - {0}  ", elementName);
                           parentNode.removeChild(node);
                           this.ELEMENT_REMOVED(elementName);
                           break;
                        }

                        if (attrname.equals("style") && this.cssUtil != null) {
                           attrvalue = this.cssUtil.cleanStyleDeclaration(attrvalue);
                           if (attrvalue != null) {
                              LOGGER.log(Level.FINE, "Altering style attribute - {0}  ", attrvalue);
                              ((Element)node).setAttribute(attrname, attrvalue);
                           } else {
                              LOGGER.log(Level.FINE, "Removing style attribute - {0}  ", attrvalue);
                              ((Element)node).removeAttribute(attrname);
                           }
                        }
                     }
                  }
               }
            }

            if (node.hasChildNodes()) {
               this.parseContentAndFilterXSS(domain, node);
            }
         }
      }
   }

   @Override
   public String balanceHTMLContent(String content, String encoding) {
      return this.filterOrBalanceHtmlContent(null, content, false);
   }

   @Override
   public void reset() {
      super.reset();
   }

   private static enum TAGS {
      HTML,
      HEAD,
      TITLE,
      BODY;

      public String startTag() {
         return "<" + StringUtil.toLowerCase(super.toString()) + ">";
      }

      public String endTag() {
         return "</" + StringUtil.toLowerCase(super.toString()) + ">";
      }
   }
}
