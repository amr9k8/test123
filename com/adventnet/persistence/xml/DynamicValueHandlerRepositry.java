package com.adventnet.persistence.xml;

import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.template.TemplateUtil;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class DynamicValueHandlerRepositry {
   private static final Logger LOGGER = Logger.getLogger(DynamicValueHandlerRepositry.class.getName());
   Document document;
   public static Hashtable dynamicHandlers = new Hashtable();
   private static Hashtable<String, XmlRowTransformer> dynamicRowHanlders = new Hashtable<>();
   private static Hashtable<String, Properties> columnvisibilityPropHanlders = new Hashtable<>();
   private static Hashtable<String, Properties> columnNamesPropHanlders = new Hashtable<>();
   private static Hashtable<String, String> tableDisplayNames = new Hashtable<>();

   public DynamicValueHandlerRepositry() {
   }

   public void parse(URL url) throws SAXException {
      LOGGER.info("Going to load DVH :: " + url.toString());
      this.loadDocument(new InputSource(url.toExternalForm()));
      this.visitDocument();
   }

   public static XmlRowTransformer getRowTransformer(String tableName) {
      return dynamicRowHanlders.get(tableName);
   }

   public static DVHandlerTemplate getDVHandlerTemplate(String tableName, String columnName) {
      String key = tableName + ":" + columnName;
      return (DVHandlerTemplate)dynamicHandlers.get(key);
   }

   public static Properties getColumnVisibilityProperties(String tableName) {
      return columnvisibilityPropHanlders.containsKey(tableName) ? columnvisibilityPropHanlders.get(tableName) : null;
   }

   public static Properties getColumnNamesProperties(String tableName) {
      return columnNamesPropHanlders.containsKey(tableName) ? columnNamesPropHanlders.get(tableName) : null;
   }

   public static String getTableDisplayName(String tableName) {
      return tableDisplayNames.containsKey(tableName) ? tableDisplayNames.get(tableName) : null;
   }

   public static String getTableName(String displayName) {
      for (Entry table : tableDisplayNames.entrySet()) {
         String tableName = table.getKey().toString();
         String disName = table.getValue().toString();
         if (disName.toLowerCase().equals(displayName)) {
            return tableName;
         }
      }

      return null;
   }

   private void loadDocument(InputSource inputsource) throws SAXException {
      try {
         DocumentBuilder documentbuilder = SecurityUtil.createDocumentBuilder(true, true, null);
         documentbuilder.setErrorHandler(this.getDefaultErrorHandler());
         documentbuilder.setEntityResolver(this.getDefaultEntityResolver());
         this.document = documentbuilder.parse(inputsource);
      } catch (Exception var4) {
         var4.printStackTrace();
         SAXException sax = new SAXException(var4);
         throw sax;
      }
   }

   protected EntityResolver getDefaultEntityResolver() {
      return new EntityResolver() {
         @Override
         public InputSource resolveEntity(String publicId, String systemId) throws SAXException {
            DynamicValueHandlerRepositry.LOGGER
               .log(Level.FINE, "dvh parser,Entered resolveEntity :: publicId :: [{0}], systemId :: [{1}]", new Object[]{publicId, systemId});
            if (publicId != null) {
               throw new SAXException("Trying to parse a PUBLIC entity");
            } else if (systemId == null) {
               throw new SAXException("SystemID cannot be [null]");
            } else if (systemId.indexOf("http:") >= 0) {
               throw new SAXException("Invalid Entity ::[" + systemId + "]");
            } else if (!systemId.endsWith(".xml")) {
               throw new SAXException(" URL :: [" + systemId + "] is not an xml file");
            } else {
               return null;
            }
         }
      };
   }

   protected ErrorHandler getDefaultErrorHandler() {
      return new ErrorHandler() {
         @Override
         public void error(SAXParseException ex) throws SAXException {
            throw ex;
         }

         @Override
         public void fatalError(SAXParseException ex) throws SAXException {
            throw ex;
         }

         @Override
         public void warning(SAXParseException ex) throws SAXException {
         }
      };
   }

   DynamicValueHandlerRepositry(Document document) {
      this.document = document;
   }

   public void visitDocument() throws SAXException {
      Element element = this.document.getDocumentElement();
      if (null != element) {
         String tagName = element.getTagName();
         if (tagName.equals("DVPHParameter")) {
            this.visitElement_DVPHParameter(element, null);
         } else if (tagName.equals("DVPHParameterList")) {
            this.visitElement_DVPHParameterList(element);
         } else if (tagName.equals("DynamicValueHandler")) {
            this.visitElement_DynamicValueHandler(element);
         } else if (tagName.equals("dynamic-value-handlers")) {
            this.visitElement_dynamic_value_handlers(element);
         }
      }
   }

   void visitElement_DVPHParameter(Element element, Properties prop) {
      String key = element.getAttribute("name");
      String value = element.getAttribute("value");
      if (value != null && key != null) {
         if ("referred-table".equals(key) && TemplateUtil.isTemplate(value)) {
            throw new UnsupportedOperationException("Not supported. [" + value + "] is a template-table");
         }

         prop.put(key, value);
      }
   }

   void visitElement_ColumnVisibilityParameter(Element element, Properties prop) {
      String key = element.getAttribute("property");
      String value = element.getAttribute("value");
      if (value != null && key != null) {
         StringTokenizer columns = new StringTokenizer(value, " *, *");
         ArrayList columnNames = new ArrayList();

         while (columns.hasMoreElements()) {
            columnNames.add(columns.nextElement());
         }

         prop.put(key, columnNames);
      }
   }

   void handleRowTransformer(Element element) throws SAXException {
      String tableName = element.getAttribute("tablename");
      String className = element.getAttribute("classname");
      if (element.hasAttribute("display-name")) {
         String displayname = element.getAttribute("display-name");
         tableDisplayNames.put(tableName, displayname);
      }

      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      Class userRowTransformer = null;
      XmlRowTransformer rowProcessInstance = null;
      Properties visibilityProps = new Properties();
      Properties columnNameProps = new Properties();

      try {
         userRowTransformer = cl.loadClass(className);
         rowProcessInstance = (XmlRowTransformer)userRowTransformer.newInstance();
         NodeList nodes = element.getChildNodes();
         int i = 0;

         while (i < nodes.getLength()) {
            Node node = nodes.item(i);
            switch (node.getNodeType()) {
               case 1:
                  Element nodeElement = (Element)node;
                  if (nodeElement.getTagName().equals("Columns_Visibility")) {
                     this.visitElement_ColumnVisibilityParameter(nodeElement, visibilityProps);
                  }

                  if (nodeElement.getTagName().equals("Columns_DisplayName")) {
                     this.visitElement_DVPHParameter(nodeElement, columnNameProps);
                  }
               case 4:
               case 7:
               default:
                  i++;
            }
         }
      } catch (Exception var13) {
         throw new SAXException(var13);
      }

      dynamicRowHanlders.put(tableName, rowProcessInstance);
      columnvisibilityPropHanlders.put(tableName, visibilityProps);
      columnNamesPropHanlders.put(tableName, columnNameProps);
   }

   Properties visitElement_DVPHParameterList(Element element) {
      NodeList nodes = element.getChildNodes();
      Properties configuredProps = new Properties();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("DVPHParameter")) {
                  this.visitElement_DVPHParameter(nodeElement, configuredProps);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return configuredProps;
   }

   void visitElement_DynamicValueHandler(Element element) throws SAXException {
      DVHandlerTemplate dVHandler = new DVHandlerTemplate();
      NamedNodeMap attrs = element.getAttributes();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("columnname")) {
            dVHandler.setColumnName(attr.getValue());
         }

         if (attr.getName().equals("class")) {
            String className = attr.getValue();

            try {
               DynamicValueHandler handler = (DynamicValueHandler)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
               dVHandler.setDynamicValueHandler(handler);
            } catch (Exception var9) {
               SAXException sax = new SAXException(var9);
               throw sax;
            }
         }

         if (attr.getName().equals("tablename")) {
            String tableName = attr.getValue();
            if (TemplateUtil.isTemplate(tableName)) {
               throw new UnsupportedOperationException("Not supported. [" + tableName + "] is a template-table");
            }

            dVHandler.setTableName(tableName);
         }
      }

      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("DVPHParameterList")) {
                  Properties props = this.visitElement_DVPHParameterList(nodeElement);
                  dVHandler.setConfiguredAttributes(props);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      String key = dVHandler.getTableName() + ":" + dVHandler.getColumnName();
      dynamicHandlers.put(key, dVHandler);
   }

   void visitElement_dynamic_value_handlers(Element element) throws SAXException {
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("DynamicValueHandler")) {
                  this.visitElement_DynamicValueHandler(nodeElement);
               } else if (nodeElement.getTagName().equals("RowTransformer")) {
                  this.handleRowTransformer(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   public static void main(String[] args) {
      try {
         URL url = new URL(URLDecoder.decode(new File("DynamicValueHandler.xml").toURI().toURL().toExternalForm(), "UTF-8"));
         DynamicValueHandlerRepositry rep = new DynamicValueHandlerRepositry();
         rep.parse(url);
         LOGGER.fine("DEBUG******" + dynamicHandlers + "**********");
         DVHandlerTemplate dv = (DVHandlerTemplate)dynamicHandlers.get("TestTable:TestColumn");
         LOGGER.fine("DEBUG******" + dv.getConfiguredAttributes() + "**********");
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
