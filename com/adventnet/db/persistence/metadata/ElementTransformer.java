package com.adventnet.db.persistence.metadata;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;
import org.xml.sax.SAXException;

public class ElementTransformer {
   private static final Logger OUT = Logger.getLogger(ElementTransformer.class.getName());

   static List<String> getNames(NodeList nodes, String tagName) {
      List<String> Names = new ArrayList<>();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         if (node.getNodeType() == 1) {
            Element nodeElement = (Element)node;
            if (nodeElement.getTagName().equals(tagName)) {
               NamedNodeMap attris = nodeElement.getAttributes();
               Attr nameattr = (Attr)attris.getNamedItem("name");
               String columnname = nameattr.getValue();
               Names.add(columnname);
            }
         }
      }

      return Names;
   }

   static String getTagValue(NodeList nodes, String tagName) {
      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)node;
            if (element.getTagName().equals(tagName)) {
               NodeList innerNodes = element.getChildNodes();

               for (int j = 0; j < innerNodes.getLength(); j++) {
                  Node innerNode = innerNodes.item(j);
                  if (innerNode.getNodeType() == 3) {
                     return ((Text)innerNode).getData();
                  }
               }
            }
         }
      }

      return null;
   }

   static List<String> getValuesList(NodeList nodes) {
      List<String> values = new ArrayList<>();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element element = (Element)node;
               if (element.getTagName().equals("value")) {
                  NodeList innernodes = element.getChildNodes();

                  for (int j = 0; j < innernodes.getLength(); j++) {
                     Node innernode = innernodes.item(j);
                     if (innernode.getNodeType() == 3) {
                        values.add(((Text)innernode).getData());
                     }
                  }
               }
            case 4:
            case 7:
         }
      }

      return values;
   }

   static List<String> getColumns(NodeList nodes, String tagName) {
      List<String> Columns = new ArrayList<>();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element element = (Element)node;
               if (element.getTagName().equals(tagName)) {
                  NodeList innernodes = element.getChildNodes();

                  for (int j = 0; j < innernodes.getLength(); j++) {
                     Node innernode = innernodes.item(j);
                     if (innernode.getNodeType() == 3) {
                        Columns.add(((Text)innernode).getData());
                     }
                  }
               }
            case 4:
            case 7:
         }
      }

      return Columns;
   }

   static Element getElement(NodeList nodes, String elementName) {
      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)node;
            if (element.getTagName().equals(elementName)) {
               return element;
            }
         }
      }

      return null;
   }

   static Element getElementByName(NodeList nodes, String elementName, String name) {
      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)node;
            String tagName = element.getTagName();
            if (tagName.equals(elementName)) {
               NamedNodeMap attris = element.getAttributes();
               Attr nameattr = (Attr)attris.getNamedItem("name");
               String Name = nameattr.getValue();
               if (Name.equals(name)) {
                  return element;
               }
            }
         }
      }

      return null;
   }

   static List<ForeignKeyColumnDefinition> getFKColumns(NodeList nodes) {
      List<ForeignKeyColumnDefinition> fkColumns = new ArrayList<>();

      for (int j = 0; j < nodes.getLength(); j++) {
         Node node = nodes.item(j);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               if (tagName.equals("fk-column")) {
                  NodeList nodelist = nodeElement.getChildNodes();
                  ForeignKeyColumnDefinition fkcd = new ForeignKeyColumnDefinition();
                  ColumnDefinition localColumnDefinition = new ColumnDefinition();
                  ColumnDefinition referenceColumnDefinition = new ColumnDefinition();
                  int i = 0;

                  for (; i < nodelist.getLength(); i++) {
                     Node nod = nodelist.item(i);
                     if (nod.getNodeType() == 1) {
                        Element element = (Element)nod;
                        if (element.getTagName().equals("fk-local-column")) {
                           NodeList innernodes = element.getChildNodes();

                           for (int k = 0; k < innernodes.getLength(); k++) {
                              Node innernode = innernodes.item(k);
                              if (innernode.getNodeType() == 3) {
                                 localColumnDefinition.setColumnName(((Text)innernode).getData());
                              }
                           }
                        } else if (element.getTagName().equals("fk-reference-column")) {
                           NodeList innernodes = element.getChildNodes();

                           for (int kx = 0; kx < innernodes.getLength(); kx++) {
                              Node innernode = innernodes.item(kx);
                              if (innernode.getNodeType() == 3) {
                                 referenceColumnDefinition.setColumnName(((Text)innernode).getData());
                              }
                           }
                        }
                     }
                  }

                  fkcd.setLocalColumnDefinition(localColumnDefinition);
                  fkcd.setReferencedColumnDefinition(referenceColumnDefinition);
                  fkColumns.add(fkcd);
               }
            case 4:
            case 7:
         }
      }

      return fkColumns;
   }

   public static DataDictionary getDataDictionary(URL ddUrl) throws ParserConfigurationException, IOException, SAXException {
      DocumentBuilderFactory builderFactory = DocumentBuilderFactory.newInstance();
      builderFactory.setAttribute("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
      builderFactory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      builderFactory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      DocumentBuilder builder = builderFactory.newDocumentBuilder();
      InputStream urlStream = null;

      DataDictionary var5;
      try {
         urlStream = ddUrl.openStream();
         Document document = builder.parse(urlStream);
         var5 = getDataDictionary(document.getDocumentElement());
      } finally {
         if (urlStream != null) {
            urlStream.close();
         }
      }

      return var5;
   }

   public static DataDictionary getDataDictionary(Element dataDictionaryElement) {
      String ddName = dataDictionaryElement.getAttribute("name");
      DataDictionary dd = new DataDictionary(ddName);
      if (dataDictionaryElement.getAttribute("template-meta-handler") != null && dataDictionaryElement.getAttribute("template-meta-handler").length() > 0) {
         dd.setTemplateMetaHandler(dataDictionaryElement.getAttribute("template-meta-handler"));
      }

      if (dataDictionaryElement.getAttribute("dc-type") != null && dataDictionaryElement.getAttribute("dc-type").length() > 0) {
         dd.setDynamicColumnType(dataDictionaryElement.getAttribute("dc-type"));
      }

      dd.setDescription(getTagValue(dataDictionaryElement.getChildNodes(), "description"));

      for (String name : getNames(dataDictionaryElement.getChildNodes(), "table")) {
         TableDefinition td = getTableDefinition(getElementByName(dataDictionaryElement.getChildNodes(), "table", name));
         dd.addTableDefinition(td);
      }

      return dd;
   }

   public static TableDefinition getTableDefinition(Element tableElement) {
      String tableName = tableElement.getAttribute("name");
      OUT.log(Level.INFO, "tableElement: {0}", tableElement);
      OUT.log(Level.INFO, "tablename: {0}", tableName);
      String moduleName = ((Element)tableElement.getParentNode()).getAttribute("name");
      OUT.log(Level.INFO, "moduleName: {0}", moduleName);
      boolean createTable = true;
      if (tableElement.getAttribute("createtable") != null && tableElement.getAttribute("createtable").length() > 0) {
         createTable = Boolean.valueOf(tableElement.getAttribute("createtable"));
      }

      boolean isSystem = false;
      boolean template = Boolean.valueOf(tableElement.getAttribute("template"));
      TableDefinition td = new TableDefinition(isSystem, createTable);
      td.setModuleName(moduleName);
      td.setTableName(tableName);
      if (tableElement.getAttribute("display-name") != null && tableElement.getAttribute("display-name").length() > 0) {
         td.setDisplayName(tableElement.getAttribute("display-name"));
      }

      td.setTemplate(template);
      String dcType = tableElement.getAttribute("dc-type");
      if (!dcType.isEmpty()) {
         td.setDynamicColumnType(dcType);
      }

      td.setDescription(getTagValue(tableElement.getChildNodes(), "description"));
      Element cols = getElement(tableElement.getChildNodes(), "columns");

      for (String name : getNames(cols.getChildNodes(), "column")) {
         ColumnDefinition column = getColumnDefinition(getElementByName(cols.getChildNodes(), "column", name));
         td.addColumnDefinition(column);
         if (column.isUnique()) {
            UniqueKeyDefinition ukd = new UniqueKeyDefinition(true);
            List ukList = td.getUniqueKeys();
            int ukNo = ukList == null ? 0 : ukList.size();
            ukd.setName(td.getTableName() + "_UK" + ukNo);
            ukd.addColumn(column.getColumnName());
            td.addUniqueKey(ukd);
         }
      }

      PrimaryKeyDefinition pk = getPrimaryKeyDefinition(getElement(tableElement.getChildNodes(), "primary-key"));
      td.setPrimaryKey(pk);
      Element fks = getElement(tableElement.getChildNodes(), "foreign-keys");
      if (fks != null) {
         for (String namex : getNames(fks.getChildNodes(), "foreign-key")) {
            ForeignKeyDefinition fk = getForeignKeyDefinition(getElementByName(fks.getChildNodes(), "foreign-key", namex));

            for (ForeignKeyColumnDefinition fkCol : fk.getForeignKeyColumns()) {
               fkCol.setLocalColumnDefinition(td.getColumnDefinitionByName(fkCol.getLocalColumnDefinition().getColumnName()));
            }

            td.addForeignKey(fk);
         }
      }

      Element uks = getElement(tableElement.getChildNodes(), "unique-keys");
      if (uks != null) {
         for (String namex : getNames(uks.getChildNodes(), "unique-key")) {
            UniqueKeyDefinition uk = getUniqueKeyDefinition(getElementByName(uks.getChildNodes(), "unique-key", namex));
            td.addUniqueKey(uk);
         }
      }

      List<String> uksToBeRemoved = new ArrayList<>();
      List<UniqueKeyDefinition> ukds = td.getUniqueKeys();
      if (ukds != null) {
         for (UniqueKeyDefinition ukDef : ukds) {
            if (pk.getColumnList().equals(ukDef.getColumns())) {
               uksToBeRemoved.add(ukDef.getName());
            }
         }
      }

      if (!uksToBeRemoved.isEmpty()) {
         for (String ukName : uksToBeRemoved) {
            td.removeUniqueKey(ukName);
         }
      }

      Element idxs = getElement(tableElement.getChildNodes(), "indexes");
      if (idxs != null) {
         for (String namex : getNames(idxs.getChildNodes(), "index")) {
            IndexDefinition idx = getIndexDefinition(getElementByName(idxs.getChildNodes(), "index", namex), td);
            boolean addThisIndex = true;
            if (pk.getColumnList().equals(idx.getColumns())) {
               addThisIndex = false;
            }

            ukds = td.getUniqueKeys();
            if (ukds != null) {
               for (UniqueKeyDefinition ukDefx : ukds) {
                  if (ukDefx.getColumns().equals(idx.getColumns())) {
                     addThisIndex = false;
                     break;
                  }
               }
            }

            for (ForeignKeyDefinition fkDef : td.getForeignKeyList()) {
               if (fkDef.getFkColumns().equals(idx.getColumns())) {
                  addThisIndex = false;
                  break;
               }
            }

            List<IndexDefinition> indexes = td.getIndexes();
            if (indexes != null) {
               for (IndexDefinition idxDef : indexes) {
                  if (idxDef.getColumns().equals(idx.getColumns())) {
                     addThisIndex = false;
                     break;
                  }
               }
            }

            if (addThisIndex) {
               td.addIndex(idx);
            }
         }
      }

      return td;
   }

   public static ColumnDefinition getColumnDefinition(Element columnElement) {
      ColumnDefinition colDef = new ColumnDefinition();
      colDef.setColumnName(columnElement.getAttribute("name"));
      if (columnElement.getAttribute("display-name") != null && columnElement.getAttribute("display-name").length() > 0) {
         colDef.setDisplayName(columnElement.getAttribute("display-name"));
      }

      colDef.setDescription(getTagValue(columnElement.getChildNodes(), "description"));
      colDef.setDataType(getTagValue(columnElement.getChildNodes(), "data-type"));
      String maxSize = getTagValue(columnElement.getChildNodes(), "max-size");
      if (maxSize != null) {
         colDef.setMaxLength(Integer.parseInt(maxSize));
      }

      String precision = getTagValue(columnElement.getChildNodes(), "precision");
      if (precision != null) {
         colDef.setPrecision(Integer.parseInt(precision));
      }

      try {
         String defaultValue = getTagValue(columnElement.getChildNodes(), "default-value");
         if (defaultValue != null) {
            colDef.setDefaultValue(defaultValue);
         }
      } catch (MetaDataException var8) {
         throw new IllegalArgumentException(var8);
      }

      String nullable = getTagValue(columnElement.getChildNodes(), "nullable");
      if (nullable != null) {
         boolean isNullable = Boolean.valueOf(nullable);
         colDef.setNullable(isNullable);
      }

      boolean isUnique = Boolean.valueOf(getTagValue(columnElement.getChildNodes(), "unique"));
      colDef.setUnique(isUnique);
      Element avElement = getElement(columnElement.getChildNodes(), "allowed-values");
      if (avElement != null) {
         colDef.setAllowedValues(getAllowedValues(avElement));
      }

      Element uvgElement = getElement(columnElement.getChildNodes(), "uniquevalue-generation");
      if (uvgElement != null) {
         colDef.setUniqueValueGeneration(getUniqueValueGeneration(uvgElement));
      }

      return colDef;
   }

   public static PrimaryKeyDefinition getPrimaryKeyDefinition(Element pkElement) {
      PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
      pkDef.setName(pkElement.getAttribute("name"));

      for (String pkCol : getColumns(pkElement.getChildNodes(), "primary-key-column")) {
         pkDef.addColumnName(pkCol);
      }

      return pkDef;
   }

   public static ForeignKeyDefinition getForeignKeyDefinition(Element fkElement) {
      ForeignKeyDefinition fkDef = new ForeignKeyDefinition();
      fkDef.setName(fkElement.getAttribute("name"));
      fkDef.setMasterTableName(fkElement.getAttribute("reference-table-name"));
      boolean isBidirectional = Boolean.valueOf(fkElement.getAttribute("isbidirectional"));
      fkDef.setBidirectional(isBidirectional);
      fkDef.setDescription(getTagValue(fkElement.getChildNodes(), "description"));
      String constraint = getTagValue(fkElement.getChildNodes(), "fk-constraints");
      if (constraint != null) {
         if (constraint.equalsIgnoreCase("ON-DELETE-CASCADE")) {
            fkDef.setConstraints(1);
         } else if (constraint.equalsIgnoreCase("ON-DELETE-SET-DEFAULT")) {
            fkDef.setConstraints(3);
         } else if (constraint.equalsIgnoreCase("ON-DELETE-SET-NULL")) {
            fkDef.setConstraints(2);
         } else if (constraint.equalsIgnoreCase("ON-DELETE-RESTRICT")) {
            fkDef.setConstraints(0);
         }
      }

      for (ForeignKeyColumnDefinition fkcd : getFKColumns(getElement(fkElement.getChildNodes(), "fk-columns").getChildNodes())) {
         fkDef.addForeignKeyColumns(fkcd);
      }

      return fkDef;
   }

   public static UniqueKeyDefinition getUniqueKeyDefinition(Element ukElement) {
      UniqueKeyDefinition ukDef = new UniqueKeyDefinition();
      ukDef.setName(ukElement.getAttribute("name"));

      for (String ukCol : getColumns(ukElement.getChildNodes(), "unique-key-column")) {
         ukDef.addColumn(ukCol);
      }

      return ukDef;
   }

   @Deprecated
   public static IndexDefinition getIndexDefinition(Element idxElement) {
      return getIndexDefinition(idxElement, null);
   }

   public static IndexDefinition getIndexDefinition(Element idxElement, TableDefinition td) {
      IndexDefinition idxDef = new IndexDefinition();
      idxDef.setName(idxElement.getAttribute("name"));

      for (int i = 0; i < idxElement.getChildNodes().getLength(); i++) {
         String columnName = null;
         int size = -1;
         Boolean isAscending = true;
         Boolean isNullsFirst = null;
         Node node = idxElement.getChildNodes().item(i);
         switch (node.getNodeType()) {
            case 1:
               Element element = (Element)node;
               if (element.getTagName().equals("index-column")) {
                  NodeList innernodes = element.getChildNodes();
                  int j = 0;

                  for (; j < innernodes.getLength(); j++) {
                     Node innernode = innernodes.item(j);
                     if (innernode.getNodeType() == 3) {
                        columnName = ((Text)innernode).getData();
                     }
                  }

                  if (element.hasAttribute("size")) {
                     size = Integer.parseInt(element.getAttribute("size"));
                  }

                  if (element.hasAttribute("isAscending")) {
                     isAscending = Boolean.valueOf(element.getAttribute("isAscending"));
                  }

                  if (element.hasAttribute("isNullsFirst")) {
                     isNullsFirst = Boolean.valueOf(element.getAttribute("isNullsFirst"));
                  }

                  IndexColumnDefinition idxColDef;
                  if (td != null) {
                     idxColDef = new IndexColumnDefinition(td.getColumnDefinitionByName(columnName), size, isAscending, isNullsFirst);
                  } else {
                     ColumnDefinition cd = new ColumnDefinition();
                     cd.setColumnName(columnName);
                     idxColDef = new IndexColumnDefinition(cd, size, isAscending, isNullsFirst);
                  }

                  idxDef.addIndexColumnDefinition(idxColDef);
               }
            case 4:
            case 7:
         }
      }

      return idxDef;
   }

   private static AllowedValues getAllowedValues(Element allowedValuesElement) {
      AllowedValues allowedValues = new AllowedValues();
      String tagValue = null;
      tagValue = getTagValue(allowedValuesElement.getChildNodes(), "from");
      if (null != tagValue) {
         allowedValues.setFromVal(tagValue);
      }

      tagValue = getTagValue(allowedValuesElement.getChildNodes(), "to");
      if (null != tagValue) {
         allowedValues.setToVal(tagValue);
      }

      String pattern = getTagValue(allowedValuesElement.getChildNodes(), "pattern");
      if (pattern != null) {
         allowedValues.setPattern(pattern);
      }

      for (String value : getValuesList(allowedValuesElement.getChildNodes())) {
         allowedValues.addValue(value);
      }

      return allowedValues;
   }

   private static UniqueValueGeneration getUniqueValueGeneration(Element uniqueValuegeneratorElement) {
      UniqueValueGeneration uvg = new UniqueValueGeneration();
      uvg.setGeneratorName(getTagValue(uniqueValuegeneratorElement.getChildNodes(), "generator-name"));
      uvg.setNameColumn(getTagValue(uniqueValuegeneratorElement.getChildNodes(), "name-column"));
      uvg.setGeneratorClass(getTagValue(uniqueValuegeneratorElement.getChildNodes(), "generator-class"));
      uvg.setInstanceSpecificSequenceGenerator(Boolean.parseBoolean(getTagValue(uniqueValuegeneratorElement.getChildNodes(), "instancespecific-seqgen")));
      boolean isTemplateTable = Boolean.valueOf(((Element)uniqueValuegeneratorElement.getParentNode().getParentNode().getParentNode()).getAttribute("template"));
      if (isTemplateTable) {
         uvg.setGeneratorType(2);
      }

      return uvg;
   }
}
