package com.adventnet.customview.service;

import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.io.IOException;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class CustomViewServiceProvidersScanner {
   Document document;
   private static final Integer[] INDICES = new Integer[]{
      new Integer(0),
      new Integer(1),
      new Integer(2),
      new Integer(3),
      new Integer(4),
      new Integer(5),
      new Integer(6),
      new Integer(7),
      new Integer(8),
      new Integer(9)
   };
   private String cvType;
   private Integer mode;
   private int index;
   private String vmString;
   DataObject cvServiceProvidersDO;
   Row cvspRow;
   Row msspRow;

   public CustomViewServiceProvidersScanner(Document document) {
      this.document = document;
   }

   public DataObject getCustomViewServiceProviders() {
      return this.cvServiceProvidersDO;
   }

   public void visitDocument() throws DataAccessException {
      Element element = this.document.getDocumentElement();
      if (element != null && element.getTagName().equals("customview-service-providers")) {
         this.visitElement_customview_service_providers(element);
      }

      if (element != null && element.getTagName().equals("customview-type")) {
         this.visitElement_customview_type(element);
      }

      if (element != null && element.getTagName().equals("core-client-service")) {
         this.visitElement_core_client_service(element);
      }

      if (element != null && element.getTagName().equals("core-server-service")) {
         this.visitElement_core_server_service(element);
      }

      if (element != null && element.getTagName().equals("remote-session-bean")) {
         this.visitElement_remote_session_bean(element);
      }

      if (element != null && element.getTagName().equals("local-session-bean")) {
         this.visitElement_local_session_bean(element);
      }

      if (element != null && element.getTagName().equals("add-on-services")) {
         this.visitElement_add_on_services(element);
      }

      if (element != null && element.getTagName().equals("client")) {
         this.visitElement_client(element);
      }

      if (element != null && element.getTagName().equals("server")) {
         this.visitElement_server(element);
      }

      if (element != null && element.getTagName().equals("service-provider")) {
         this.visitElement_service_provider(element);
      }
   }

   void visitElement_customview_service_providers(Element element) throws DataAccessException {
      this.cvServiceProvidersDO = DataAccess.constructDataObject();
      this.cvspRow = new Row("CustomViewServiceProviders");
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("customview-type")) {
                  this.visitElement_customview_type(nodeElement);
               }

               if (nodeElement.getTagName().equals("core-client-service")) {
                  this.visitElement_core_client_service(nodeElement);
               }

               if (nodeElement.getTagName().equals("core-server-service")) {
                  this.visitElement_core_server_service(nodeElement);
               }

               if (nodeElement.getTagName().equals("remote-session-bean")) {
                  this.visitElement_remote_session_bean(nodeElement);
               }

               if (nodeElement.getTagName().equals("local-session-bean")) {
                  this.visitElement_local_session_bean(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_customview_type(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               this.cvType = ((Text)node).getData();
               this.cvspRow.set("CVTYPE", this.cvType);
         }
      }
   }

   void visitElement_core_client_service(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               this.cvspRow.set("CORECLIENTSERVICE", ((Text)node).getData());
         }
      }
   }

   void visitElement_core_server_service(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               this.cvspRow.set("CORESERVERSERVICE", ((Text)node).getData());
               this.cvServiceProvidersDO.addRow(this.cvspRow);
         }
      }
   }

   void visitElement_remote_session_bean(Element element) throws DataAccessException {
      this.msspRow = new Row("ModeSpecificServiceProviders");
      this.msspRow.set("CVTYPE", this.cvspRow.get("CVTYPE"));
      this.mode = new Integer(2);
      this.msspRow.set("COMM_MODE", this.mode);
      this.cvServiceProvidersDO.addRow(this.msspRow);
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("add-on-services")) {
                  this.visitElement_add_on_services(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_local_session_bean(Element element) throws DataAccessException {
      this.msspRow = new Row("ModeSpecificServiceProviders");
      this.msspRow.set("CVTYPE", this.cvspRow.get("CVTYPE"));
      this.mode = new Integer(1);
      this.msspRow.set("COMM_MODE", this.mode);
      this.cvServiceProvidersDO.addRow(this.msspRow);
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("add-on-services")) {
                  this.visitElement_add_on_services(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_add_on_services(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("client")) {
                  this.index = 0;
                  this.vmString = "Client";
                  this.visitElement_client(nodeElement);
               }

               if (nodeElement.getTagName().equals("server")) {
                  this.index = 0;
                  this.vmString = "Server";
                  this.visitElement_server(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_client(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("service-provider")) {
                  this.visitElement_service_provider(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_server(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("service-provider")) {
                  this.visitElement_service_provider(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_service_provider(Element element) throws DataAccessException {
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               Row spRow = new Row(this.vmString + "ServiceProviders");
               spRow.set("CVTYPE", this.cvType);
               spRow.set("COMM_MODE", this.mode);
               spRow.set("SERVICEPROVIDER", ((Text)node).getData());
               spRow.set("SPINDEX", INDICES[this.index++]);
               this.cvServiceProvidersDO.addRow(spRow);
         }
      }
   }

   public static void main(String[] args) throws ParserConfigurationException, SAXException, DataAccessException, IOException {
      if (args != null && args.length == 1) {
         DocumentBuilder builder = SecurityUtil.createDocumentBuilder(true, false, null);
         Document document = builder.parse(new InputSource(args[0]));
         CustomViewServiceProvidersScanner scanner = new CustomViewServiceProvidersScanner(document);
         scanner.visitDocument();
         System.out.println(" scanner.getCustomViewServiceProviders().....");
         System.out.println(scanner.getCustomViewServiceProviders());
      } else {
         usage();
      }
   }

   public static void usage() {
      System.out.println(" java ServiceProvidersConfigScanner ServiceProvidersConfigFile");
   }
}
