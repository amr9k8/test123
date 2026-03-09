package com.adventnet.iam.security;

import com.adventnet.iam.xss.XSSUtil;
import java.io.ByteArrayInputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.EntityResolver;

public class XMLXSSRemover {
   static final Logger logger = Logger.getLogger(XMLXSSRemover.class.getName());
   String xssPatternName = null;
   String xmlString = null;
   XSSUtil xssUtil = null;
   EntityResolver dummyEntityResolver = null;
   private boolean allowInlineEntityExpansion = false;

   public XMLXSSRemover(SecurityRequestWrapper request, String xmlString, String xssPatternName) {
      this.xmlString = xmlString;
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
      if (!"escape".equalsIgnoreCase(xssPatternName) && (!"throwerror".equalsIgnoreCase(xssPatternName) || !filterConfig.isXSSPatternDetectEnabled())) {
         this.xssUtil = filterConfig.getXSSUtil(xssPatternName);
         if (this.xssUtil == null) {
            throw new IAMSecurityException("XSS Pattern definition for the pattern name '" + xssPatternName + "' is not found : ");
         }
      } else {
         this.xssPatternName = xssPatternName;
      }

      this.dummyEntityResolver = new DummyEntityResolver();
   }

   public XMLXSSRemover(SecurityRequestWrapper request, String xmlString, String xssPatternName, boolean allowInlineEntityExpansion) {
      this(request, xmlString, xssPatternName);
      this.allowInlineEntityExpansion = allowInlineEntityExpansion;
   }

   public Element filterXSS() {
      Document xmlDocument = null;

      try {
         xmlDocument = SecurityUtil.createDocumentBuilder(this.allowInlineEntityExpansion, false, null)
            .parse(new ByteArrayInputStream(this.xmlString.getBytes()));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occurred while parsing XML . Exception Message :\"{0}\"", var3.getMessage());
         throw new IAMSecurityException("UNABLE_TO_PARSE_DOCUMENT");
      }

      Element root = xmlDocument.getDocumentElement();
      this.processElement(root);
      return root;
   }

   private void processChildNodes(NodeList lists) {
      if (lists != null && lists.getLength() > 0) {
         for (int i = 0; i < lists.getLength(); i++) {
            if (lists.item(i).getNodeType() == 1) {
               Element element = (Element)lists.item(i);
               this.processElement(element);
            } else if (lists.item(i).getNodeType() == 3) {
               this.processNode(lists.item(i));
            }
         }
      }
   }

   private void processNode(Node item) {
      if (item.getNodeType() == 2) {
         item.setNodeValue(this.filterXSSInContent(item.getNodeValue()));
      } else if (item.getNodeType() == 3) {
         String textContent = item.getTextContent();
         item.setTextContent(this.filterXSSInContent(textContent));
      }
   }

   public void processElement(Element ele) {
      if (ele.hasAttributes()) {
         NamedNodeMap map = ele.getAttributes();

         for (int i = 0; i < map.getLength(); i++) {
            this.processNode(map.item(i));
         }
      }

      if (ele.hasChildNodes()) {
         this.processChildNodes(ele.getChildNodes());
      }
   }

   private String filterXSSInContent(String nodeValue) {
      if (this.xssUtil != null) {
         return this.xssUtil.filterXSS(nodeValue);
      } else if ("escape".equalsIgnoreCase(this.xssPatternName)) {
         return SecurityUtil.escapeHTMLTags(nodeValue);
      } else if ("throwerror".equalsIgnoreCase(this.xssPatternName)) {
         if (SecurityUtil.detectXSS(nodeValue)) {
            throw new IAMSecurityException("XSS_DETECTED");
         } else {
            return nodeValue;
         }
      } else {
         return nodeValue;
      }
   }
}
