package com.zoho.waf.internal.util;

import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.transform.Source;
import javax.xml.transform.Templates;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

public class CloudWAFToSecurityXML {
   private static final Logger LOGGER = Logger.getLogger(CloudWAFToSecurityXML.class.getName());
   private static final String XSL_FILE = "cloudwaf-to-wafagent.xsl";
   private static final Templates XSL_TEMPLATES = parseXSLTemplates(
      new StreamSource(CloudWAFToSecurityXML.class.getResourceAsStream("cloudwaf-to-wafagent.xsl"))
   );

   public static void main(String[] args) throws SAXException, IOException {
      File xmlFile = new File("/home/local/ZOHOCORP/anand-8434/Work/CloudWAF/fe_new_to_old_xml_format/cloudwaf/resources/test/tool/security-http-test.xml");
      Document document = XMLUtil.parse(xmlFile);
   }

   public static String toSecurityXML(String content) throws SAXException, IOException {
      return toSecurityXML(content, CloudWAFToSecurityXML.VERBOSE.INFO);
   }

   public static String toSecurityXML(String content, String verbose) throws SAXException, IOException {
      CloudWAFToSecurityXML.VERBOSE verboseType = CloudWAFToSecurityXML.VERBOSE.INFO;
      if (verbose != null) {
         try {
            verboseType = CloudWAFToSecurityXML.VERBOSE.valueOf(StringUtil.toUpperCase(verbose));
         } catch (IllegalArgumentException var4) {
            LOGGER.log(Level.SEVERE, "Invalid verbose: \"{0}\" and Exception: {1}", new Object[]{verbose, var4.getMessage()});
         }
      }

      return toSecurityXML(content, verboseType);
   }

   public static String toSecurityXML(String content, CloudWAFToSecurityXML.VERBOSE verbose) throws SAXException, IOException {
      return toSecurityXML(XMLUtil.parse(content), verbose);
   }

   public static String toSecurityXML(Document document) {
      return toSecurityXML(document, CloudWAFToSecurityXML.VERBOSE.INFO);
   }

   public static String toSecurityXML(Document document, CloudWAFToSecurityXML.VERBOSE verbose) {
      try {
         Transformer transformer = XSL_TEMPLATES.newTransformer();
         transformer.setParameter("verbose", verbose.getValue());
         DOMSource source = new DOMSource(document);
         StringWriter sw = new StringWriter();
         StreamResult result = new StreamResult(sw);
         transformer.transform(source, result);
         return sw.toString();
      } catch (TransformerException var6) {
         LOGGER.log(Level.SEVERE, "Transformation error: {0}", var6.getMessage());
         return null;
      }
   }

   static Templates parseXSLTemplates(Source source) {
      try {
         TransformerFactory factory = TransformerFactory.newInstance("com.sun.org.apache.xalan.internal.xsltc.trax.TransformerFactoryImpl", null);
         return factory.newTemplates(source);
      } catch (TransformerConfigurationException var2) {
         LOGGER.log(Level.SEVERE, "Failed to create XSL templates from \"{0}\". Exception: {1}", new Object[]{source.getSystemId(), var2.getMessage()});
         return null;
      }
   }

   public static enum VERBOSE {
      INFO("info"),
      WARNING("warning"),
      NONE("none");

      private final String value;

      private VERBOSE(String value) {
         this.value = value;
      }

      String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static CloudWAFToSecurityXML.VERBOSE[] $values() {
         return new CloudWAFToSecurityXML.VERBOSE[]{INFO, WARNING, NONE};
      }
   }
}
