package com.zoho.waf.util;

import com.zoho.waf.util.xml.DOMParserAPI;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.URIResolver;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.apache.xerces.util.SecurityManager;
import org.jdom2.JDOMException;
import org.jdom2.filter.Filters;
import org.jdom2.input.SAXBuilder;
import org.jdom2.output.Format;
import org.jdom2.output.XMLOutputter;
import org.jdom2.xpath.XPathExpression;
import org.jdom2.xpath.XPathFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class XMLUtil {
   private static final Logger LOGGER = Logger.getLogger(XMLUtil.class.getName());

   public static Document parse(String content) throws SAXException, IOException {
      return DOMParserAPI.getDocumentBuilder().parse(new InputSource(new StringReader(content)));
   }

   public static Document parse(URL url) throws SAXException, IOException {
      return DOMParserAPI.getDocumentBuilder().parse(url.openStream());
   }

   public static Document parse(File file) throws SAXException, IOException {
      return DOMParserAPI.getDocumentBuilder().parse(file);
   }

   public static Document parse(File file, Properties properties) throws SAXException, IOException {
      return DOMParserAPI.getDocumentBuilder(false, false, properties).parse(file);
   }

   public static Document parse(InputStream inputStream) throws SAXException, IOException {
      return DOMParserAPI.getDocumentBuilder().parse(inputStream);
   }

   public static String normalizeKey(String key) {
      return StringUtil.toLowerCase(key).replace('_', '-');
   }

   public static List<Element> getChildElementsByNormalizedTagName(Element element, String tagName) {
      return getChildElementsByTagName(element, normalizeKey(tagName));
   }

   public static List<Element> getChildElementsByTagName(Element element, String tagName) {
      List<Element> childElementList = new ArrayList<>();

      for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
         if (childNode.getNodeType() == 1 && childNode.getNodeName().equalsIgnoreCase(tagName)) {
            childElementList.add((Element)childNode);
         }
      }

      return childElementList;
   }

   public static Element getFirstChildElementByNormalizedTagName(Element element, String tagName) {
      return getFirstChildElementByTagName(element, normalizeKey(tagName));
   }

   public static Element getFirstChildElementByTagName(Element element, String tagName) {
      if (element != null) {
         for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
            if (childNode.getNodeType() == 1 && childNode.getNodeName().equalsIgnoreCase(tagName)) {
               return (Element)childNode;
            }
         }
      }

      return null;
   }

   public static List<Element> getUniqueChildNodes(Element element) {
      List<Element> nodeList = new ArrayList<>();
      List<String> eleNameList = new ArrayList<>();

      for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
         String nodeName = StringUtil.toLowerCase(childNode.getNodeName());
         if (childNode.getNodeType() == 1 && !eleNameList.contains(nodeName)) {
            Element childElement = (Element)childNode;
            nodeList.add(childElement);
            eleNameList.add(nodeName);
         }
      }

      return nodeList;
   }

   public static List<Element> getChildElements(Element element) {
      List<Element> elementList = new ArrayList<>();

      for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
         String nodeName = StringUtil.toLowerCase(childNode.getNodeName());
         if (childNode.getNodeType() == 1) {
            Element childElement = (Element)childNode;
            elementList.add(childElement);
         }
      }

      return elementList;
   }

   public static boolean isValidAttrValue(String value) {
      return value != null && !"".equals(value);
   }

   public static String getNormalizedAttribute(Element element, String attributeName) {
      return element != null ? getAttribute(element, normalizeKey(attributeName), null) : null;
   }

   public static String getAttribute(Element element, String attributeName) {
      return element != null ? getAttribute(element, attributeName, null) : null;
   }

   public static String getAttribute(Element element, String attributeName, String defaultValue) {
      String attrValue = element.getAttribute(attributeName);
      return isValidAttrValue(attrValue) ? attrValue : defaultValue;
   }

   public static String getAttributeFromParentNode(Element element, String attributeName) {
      return getAttributeFromParentNode(element, attributeName, null);
   }

   public static String getAttributeFromParentNode(Element element, String attributeName, String defaultValue) {
      return getAttribute(element, attributeName, defaultValue, 1);
   }

   public static String getAttribute(Element element, String attributeName, String defaultValue, int parentNodeLevel) {
      String attrValue = element.getAttribute(attributeName);
      if (isValidAttrValue(attrValue)) {
         return attrValue;
      } else {
         return parentNodeLevel > 0 ? getAttribute((Element)element.getParentNode(), attributeName, defaultValue, parentNodeLevel - 1) : defaultValue;
      }
   }

   public static void setParent(Element element, Object rule) {
      element.setUserData("parentrule", rule, null);
   }

   public static Object getParent(Element element) {
      return element.getUserData("parentrule");
   }

   public static String getData(Element element) {
      return element.getTextContent();
   }

   public static List<Element> getAllElements(Element element) {
      List<Element> elements = new ArrayList<>();
      NodeList nodeList = element.getElementsByTagName("*");

      for (int i = 0; i < nodeList.getLength(); i++) {
         Node node = nodeList.item(i);
         if (node.getNodeType() == 1) {
            elements.add((Element)node);
         }
      }

      return elements;
   }

   public static String toString(Node node) throws Exception {
      DOMSource domSource = new DOMSource(node);
      StringWriter writer = new StringWriter();
      StreamResult result = new StreamResult(writer);
      TransformerFactory tf = createTransformerFactory(false);
      Transformer transformer = tf.newTransformer();
      transformer.transform(domSource, result);
      return writer.toString();
   }

   public static String toString(Document doc) throws Exception {
      return toString((Node)doc);
   }

   public static TransformerFactory createTransformerFactory(boolean allowExternalStyleSheet) {
      TransformerFactory tFactory = TransformerFactory.newInstance();
      if (!allowExternalStyleSheet) {
         tFactory.setURIResolver(new URIResolver() {
            @Override
            public Source resolve(String href, String base) throws TransformerException {
               return new StreamSource(new StringReader("<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"/>"));
            }
         });
      }

      return tFactory;
   }

   public static List<String> getChildKeys(Element element) {
      List<String> keys = new ArrayList<>();
      if (element.hasAttributes()) {
         NamedNodeMap attributes = element.getAttributes();

         for (int i = 0; i < attributes.getLength(); i++) {
            keys.add(attributes.item(i).getNodeName().toUpperCase());
         }
      }

      if (element.hasChildNodes()) {
         for (Element childElement : getChildElements(element)) {
            keys.add(childElement.getNodeName().toUpperCase());
         }
      }

      return keys;
   }

   public static SAXBuilder getSAXBuilder() {
      SAXBuilder saxBuilder = new SAXBuilder();
      saxBuilder.setExpandEntities(false);
      saxBuilder.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
      return saxBuilder;
   }

   public static org.jdom2.Document saxParseXML(String filePath) throws JDOMException, IOException {
      return saxParseXML(new File(filePath));
   }

   public static org.jdom2.Document saxParseXML(File file) throws JDOMException, IOException {
      return getSAXBuilder().build(file);
   }

   public static org.jdom2.Document saxParseXMLfromString(String xmlString) throws JDOMException, IOException {
      return getSAXBuilder().build(new StringReader(xmlString));
   }

   public static String getXMLAttributeValue(org.jdom2.Element element, String attributeName, String defaultValue) {
      String value = element.getAttributeValue(attributeName);
      return value != null && value != "" ? value : defaultValue;
   }

   public static List<org.jdom2.Element> evaluate(String xPath, org.jdom2.Document doc) {
      XPathExpression<org.jdom2.Element> expr = XPathFactory.instance().compile(xPath, Filters.element());
      return expr.evaluate(doc);
   }

   public static org.jdom2.Document parseXMLWithLineNumber(File file) throws IOException, SAXException {
      org.jdom2.Document doc = new org.jdom2.Document();
      SAXHandler handler = new SAXHandler(doc);
      SAXParser saxParser = getSaxParser();
      if (saxParser != null) {
         saxParser.parse(file, handler);
      }

      return doc;
   }

   public static org.jdom2.Document parseXMLWithLineNumber(InputStream in) throws IOException, SAXException {
      org.jdom2.Document doc = new org.jdom2.Document();
      SAXHandler handler = new SAXHandler(doc);
      SAXParser saxParser = getSaxParser();
      if (saxParser != null) {
         saxParser.parse(in, handler);
      }

      return doc;
   }

   public static SAXParser getSaxParser() {
      try {
         SAXParser saxParser = getSAXParserFactory().newSAXParser();
         SecurityManager manager = new SecurityManager();
         manager.setEntityExpansionLimit(0);
         saxParser.setProperty("http://apache.org/xml/properties/security-manager", manager);
         return saxParser;
      } catch (SAXException | ParserConfigurationException var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while creating xml builders and parsers, Exception {0}", new Object[]{var2.getMessage()});
         return null;
      }
   }

   private static SAXParserFactory getSAXParserFactory() throws SAXException, ParserConfigurationException {
      SAXParserFactory saxFactory = SAXParserFactory.newInstance();
      saxFactory.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
      saxFactory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      saxFactory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      saxFactory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      saxFactory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
      return saxFactory;
   }

   public static XMLOutputter getXMLWriter() {
      Format prettyFormat = Format.getPrettyFormat();
      prettyFormat.setLineSeparator(System.getProperty("line.separator"));
      return new XMLOutputter(prettyFormat);
   }
}
