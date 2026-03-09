package com.adventnet.iam.xss;

import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.htmlunit.cyberneko.HTMLElements;
import org.htmlunit.cyberneko.HTMLElements.Element;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;

public class XSSElementRemover extends ElementRemover {
   public static final Logger LOGGER = Logger.getLogger(XSSElementRemover.class.getName());
   HTMLElements htmlElements = null;
   public XSSFilterConfiguration xssFilterConf = null;
   public CSSUtil cssUtil = null;
   private boolean emptyElement;
   private String domain = null;
   private static final Pattern IE_CONDITIONAL_COMMENT = Pattern.compile("<?!?\\[\\s*(?:end)?if[^]]*\\]>?", 2);
   short currentElementCode = -1;
   List<String> removedElementsList = null;
   boolean altered = false;

   public XSSElementRemover() {
      this.htmlElements = new HTMLElements();
   }

   public void setDomain(String domain) {
      this.domain = domain;
   }

   @Override
   public void comment(XMLString text, Augmentations augs) throws XNIException {
      String commStr = text.toString();
      LOGGER.log(Level.FINE, "Element Value : {0} ", commStr);
      boolean isCDATA = commStr.startsWith("[CDATA[");
      boolean removeContent = isCDATA ? this.xssFilterConf.removeCData : this.xssFilterConf.removeComments;
      this.SET_ALTERED();
      if (!removeContent && !XSSUtil.detect(commStr, false)) {
         String pureComment = null;
         if (!isCDATA && !(pureComment = IE_CONDITIONAL_COMMENT.matcher(commStr).replaceAll("")).equals(commStr)) {
            text = new XMLString(pureComment.toCharArray(), 0, pureComment.length());
         }

         super.comment(text, augs);
      }
   }

   @Override
   public void characters(XMLString text, Augmentations augs) throws XNIException {
      try {
         String elemValue = text.toString();
         LOGGER.log(Level.FINE, "Element Value : {0} ", elemValue);
         if (this.xssFilterConf != null && elemValue != null && !elemValue.equals("")) {
            boolean isXss = this.xssFilterConf.getRemoveElementValue(elemValue);
            if (isXss) {
               this.SET_ALTERED();
               return;
            }

            if (this.xssFilterConf.encodeElementValuesMarkupEntities && this.isTextTag(this.currentElementCode)) {
               boolean isStyle = this.currentElementCode == 120;
               elemValue = this.xssFilterConf.encodeElementValuesMarkupEntities(elemValue, isStyle);
               char[] valArray = elemValue.toCharArray();
               text = new XMLString(valArray, 0, valArray.length);
               this.SET_ALTERED();
            }
         }

         if (this.xssFilterConf != null && this.cssUtil != null && this.currentElementCode == 120) {
            elemValue = this.cssUtil.cleanStyleSheet(elemValue);
            if (elemValue == null) {
               LOGGER.log(Level.WARNING, "Unable to parse style element as the element value is null / Invalid syntax . Removing");
               return;
            }

            char[] valArray = elemValue.toCharArray();
            if (valArray != null) {
               text = new XMLString(valArray, 0, valArray.length);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.WARNING, "{0}", var7.getMessage());
      }

      super.characters(text, augs);
   }

   private boolean isTextTag(short currentElementCode) {
      switch (currentElementCode) {
         case 28:
         case 61:
         case 86:
         case 87:
         case 89:
         case 97:
         case 109:
         case 120:
         case 129:
         case 134:
         case 145:
            return true;
         default:
            return false;
      }
   }

   @Override
   protected boolean elementAccepted(String element) {
      return true;
   }

   @Override
   public void emptyElement(QName element, XMLAttributes attributes, Augmentations augs) throws XNIException {
      if (this.htmlElements.getElement(element.getRawname()).isEmpty()) {
         this.emptyElement = true;
         super.emptyElement(element, attributes, augs);
         this.emptyElement = false;
      } else {
         this.startElement(element, attributes, augs);
      }
   }

   @Override
   protected boolean handleOpenTag(QName element, XMLAttributes attributes) {
      if (this.xssFilterConf == null) {
         LOGGER.log(Level.SEVERE, "No XSS Filter Configuration.");
         return true;
      } else {
         String elementName = StringUtil.toLowerCase(element.getRawname()).trim();
         LOGGER.log(Level.FINE, "Element - {0}", new Object[]{elementName});
         if ("script".equalsIgnoreCase(elementName) && this.domain != null) {
            String srcValue = attributes.getValue("src");
            if (this.xssFilterConf.isAllowedScript(this.domain, srcValue)) {
               return true;
            }
         }

         XSSFilterConfiguration.AttributeValue insertAttrValue = this.xssFilterConf.getInsertAttribute(elementName);
         if (insertAttrValue != null) {
            LOGGER.log(Level.FINE, "Inserting atribute value {0} - {1}", new Object[]{insertAttrValue.name, insertAttrValue.value});
            int index = attributes.getIndex(insertAttrValue.name);
            if (index != -1) {
               attributes.setValue(index, insertAttrValue.value);
            } else {
               attributes.addAttribute(new QName(null, null, insertAttrValue.name, null), null, insertAttrValue.value);
            }

            this.SET_ALTERED();
         }

         if (this.xssFilterConf.isRemoveElement(elementName)) {
            LOGGER.log(Level.FINE, "Removing element - {0}", new Object[]{elementName});
            if (!this.emptyElement) {
               this.fRemovalElementDepth = this.fElementDepth;
            }

            this.ELEMENT_REMOVED(elementName);
            return false;
         } else {
            int attributeCount = attributes.getLength();

            for (int i = 0; i < attributeCount; i++) {
               String aname = StringUtil.toLowerCase(attributes.getQName(i)).trim();
               String aval = attributes.getValue(i).trim();
               String avalLower = StringUtil.toLowerCase(aval);
               LOGGER.log(Level.FINE, "RemElemAttr: Attr Name : {0} value {1}", new Object[]{aname, aval});
               int removeType = this.xssFilterConf.removeXSSElementOrAttribute(elementName, aname, avalLower);
               if (removeType == 2) {
                  LOGGER.log(Level.FINE, "Removing attribute - {0} - {1} - {2}", new Object[]{elementName, aname, aval});
                  attributes.removeAttributeAt(i--);
                  attributeCount--;
                  this.SET_ALTERED();
               } else {
                  if (removeType == 1) {
                     LOGGER.log(Level.FINE, "Removing ElementName - {0} - {1} - {2}", new Object[]{elementName, aname, aval});
                     if (!this.emptyElement) {
                        this.fRemovalElementDepth = this.fElementDepth;
                     }

                     this.ELEMENT_REMOVED(elementName);
                     return false;
                  }

                  if (aname.equals("style") && this.cssUtil != null) {
                     aval = this.cssUtil.cleanStyleDeclaration(aval);
                     if (aval != null) {
                        attributes.setValue(i, aval);
                     } else {
                        LOGGER.log(Level.FINE, "Removing attribute - {0} - {1} - {2}", new Object[]{elementName, aname, aval});
                        attributes.removeAttributeAt(i--);
                        attributeCount--;
                     }
                  }
               }
            }

            return true;
         }
      }
   }

   @Override
   public void startElement(QName element, XMLAttributes attributes, Augmentations augs) throws XNIException {
      Element elem = this.htmlElements.getElement(element.getRawname());
      this.currentElementCode = elem.code;
      super.startElement(element, attributes, augs);
   }

   @Override
   public void endElement(QName element, Augmentations augs) throws XNIException {
      this.currentElementCode = -1;
      super.endElement(element, augs);
   }

   public void doctypeDecl(String root, String publicId, String systemId, Augmentations augs) throws XNIException {
      this.SET_ALTERED();
      if (this.xssFilterConf.isAllowDoctype() && XSSUtil.isValidHTMLDoctypeDeclaration(root, publicId, systemId)) {
         super.doctypeDecl(root, publicId, systemId, augs);
      }
   }

   void SET_ALTERED() {
      if (!this.altered) {
         this.altered = true;
      }
   }

   void ELEMENT_REMOVED(String elementName) {
      if (this.removedElementsList == null) {
         this.removedElementsList = new ArrayList<>();
      }

      this.removedElementsList.add(StringUtil.toLowerCase(elementName));
      this.SET_ALTERED();
   }
}
