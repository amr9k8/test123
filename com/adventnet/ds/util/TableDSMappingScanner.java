package com.adventnet.ds.util;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;

public class TableDSMappingScanner {
   Document document;
   private static TableDSMappingScanner tabMap = null;
   private static DataObject tabDSDo = null;
   private static final Logger LOGGER = Logger.getLogger(TableDSMappingScanner.class.getName());

   private TableDSMappingScanner() {
   }

   public static TableDSMappingScanner getInstance() {
      if (tabMap == null) {
         tabMap = new TableDSMappingScanner();

         try {
            tabDSDo = DataAccess.constructDataObject();
         } catch (DataAccessException var1) {
            LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var1);
         }
      }

      return tabMap;
   }

   public static DataObject getTableDSMapping() {
      return tabDSDo;
   }

   public void visitDocument(Document document) {
      Element element = document.getDocumentElement();
      if (element != null && element.getTagName().equals("table-ds-mapping")) {
         this.visitElement_table_ds_mapping(element);
      }
   }

   void visitElement_table_ds_mapping(Element element) {
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("table")) {
                  this.visitElement_table(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   void visitElement_table(Element element) {
      NamedNodeMap attrs = element.getAttributes();
      String tabName = null;

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            tabName = attr.getValue();
         }
      }

      NodeList nodes = element.getChildNodes();
      List dataSources = null;
      int ix = 0;

      while (ix < nodes.getLength()) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("datasources")) {
                  dataSources = this.visitElement_datasources(nodeElement);
               }
            case 4:
            case 7:
            default:
               ix++;
         }
      }

      for (int ixx = 0; ixx < dataSources.size(); ixx++) {
         String dsName = (String)dataSources.get(ixx);
         Row tabDSRow = new Row("TableDSMap");
         tabDSRow.set("TABLENAME", tabName);
         tabDSRow.set("DSNAME", dsName);

         try {
            tabDSDo.addRow(tabDSRow);
         } catch (DataAccessException var10) {
            LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var10);
         }
      }
   }

   List visitElement_datasources(Element element) {
      List dataSources = new ArrayList();
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("datasource")) {
                  String dataSourceName = this.visitElement_datasource(nodeElement);
                  dataSources.add(dataSourceName);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return dataSources;
   }

   String visitElement_datasource(Element element) {
      String dataSourceName = null;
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
               dataSourceName = ((Text)node).getData();
         }
      }

      return dataSourceName;
   }
}
