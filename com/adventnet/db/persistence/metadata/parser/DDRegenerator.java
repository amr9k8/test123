package com.adventnet.db.persistence.metadata.parser;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.DOMImplementation;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentType;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class DDRegenerator {
   private Map<String, Node> tableMap = new LinkedHashMap<>();
   private static final Logger LOGGER = Logger.getLogger(DDRegenerator.class.getName());
   private boolean resolveEntireDDFile = false;
   private Document document = null;
   private File ddFile = null;

   private DDRegenerator() {
   }

   private void initialize() {
      try {
         this.getDocument(this.ddFile);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      NodeList tableNodes = this.document.getElementsByTagName("table");

      for (int tab = 0; tab < tableNodes.getLength(); tab++) {
         Node table = tableNodes.item(tab);
         this.tableMap.put(table.getAttributes().getNamedItem("name").getNodeValue(), table);
      }
   }

   public static DDRegenerator build() {
      return new DDRegenerator();
   }

   public DDRegenerator withDDFile(File ddFile) {
      this.ddFile = ddFile;
      this.initialize();
      return this;
   }

   public Document getDocument(File file) throws Exception {
      this.document = DataDictionaryParser.getDocument(file.toURI().toURL(), null);
      return this.document;
   }

   public void callTransformer() throws Exception {
      TransformerFactory transformerfactory = TransformerFactory.newInstance();
      Transformer transformer = transformerfactory.newTransformer();
      DOMImplementation domImplementation = this.document.getImplementation();
      DocumentType docType = domImplementation.createDocumentType("docType", null, "data-dictionary.dtd");
      transformer.setOutputProperty("doctype-system", docType.getSystemId());
      transformer.setOutputProperty("indent", "yes");
      transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
      DOMSource source = new DOMSource(this.document);
      StreamResult result = new StreamResult(this.ddFile);
      transformer.transform(source, result);
   }

   private boolean isColumnInUKORPK(String columnName, Node tableNode) {
      List<String> pkColumn = this.getPKColumns(tableNode, null);
      List<Node> uks = this.getUniqueKeys(tableNode);
      if (pkColumn.size() == 1 && pkColumn.contains(columnName)) {
         return true;
      } else {
         for (Node uk : uks) {
            if (this.getUKColumns(uk, "", null).size() == 1 && this.getUKColumns(uk, "", null).contains(columnName)) {
               return true;
            }
         }

         return false;
      }
   }

   private List<String> getPKColumns(Node primaryKeyNode, ValidationsCodeStore warStore) {
      List<String> pkColumns = new ArrayList<>();
      NodeList pkList = primaryKeyNode.getChildNodes();

      for (int i = 0; i < pkList.getLength(); i++) {
         if (pkList.item(i).getNodeName().equals("primary-key")) {
            primaryKeyNode = pkList.item(i);
         }
      }

      NodeList pkColList = primaryKeyNode.getChildNodes();

      for (int ind = 0; ind < pkColList.getLength(); ind++) {
         Node pkColNode = pkColList.item(ind);
         if (pkColNode.getNodeName().equals("primary-key-column")) {
            if (!pkColumns.contains(pkColNode.getTextContent())) {
               pkColumns.add(pkColNode.getTextContent());
            } else if (warStore != null && warStore == ValidationsCodeStore.PRIMARY_KEY_NAME_DUP_COLS) {
               primaryKeyNode.removeChild(pkColNode);
            }
         }
      }

      return pkColumns;
   }

   private void addUniqueKeyTag(Document document, String text, Node tableNode) {
      try {
         int number = 1;
         String tableName = tableNode.getAttributes().getNamedItem("name").getNodeValue();
         Element uniqueElement = document.createElement("unique-keys");
         Element uniqueKeyElement = document.createElement("unique-key");
         uniqueKeyElement.setAttribute("name", tableName + "_UK" + number);
         String nameSet = uniqueKeyElement.getAttribute("name");
         boolean flag = false;
         int index = 0;
         Node indexNode = null;
         List<String> ukNameList = new ArrayList<>();
         NodeList childNodes = tableNode.getChildNodes();

         for (int j = 0; j < childNodes.getLength(); j++) {
            Node child = childNodes.item(j);
            if (child.getNodeName().equals("unique-keys")) {
               flag = true;
               index = j;
               NodeList ukList = child.getChildNodes();

               for (int ukIndex = 0; ukIndex < ukList.getLength(); ukIndex++) {
                  Node uk = ukList.item(ukIndex);
                  if (uk.getNodeName().equals("unique-key")) {
                     ukNameList.add(uk.getAttributes().getNamedItem("name").getNodeValue());
                  }
               }

               while (ukNameList.stream().anyMatch(nameSet::equalsIgnoreCase)) {
                  uniqueKeyElement.setAttribute("name", tableName + "_UK" + ++number);
                  nameSet = uniqueKeyElement.getAttribute("name");
               }
            }

            if (child.getNodeName().equals("indexes")) {
               indexNode = child;
            }
         }

         if (!flag) {
            uniqueElement.appendChild(uniqueKeyElement).appendChild(document.createElement("unique-key-column")).appendChild(document.createTextNode(text));
            tableNode.insertBefore(uniqueElement, indexNode);
         } else {
            Node uniqueKeysNode = childNodes.item(index);
            uniqueKeysNode.appendChild(uniqueKeyElement).appendChild(document.createElement("unique-key-column")).appendChild(document.createTextNode(text));
            tableNode.insertBefore(uniqueKeysNode, indexNode);
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, var19.getMessage(), (Throwable)var19);
      }
   }

   private void resolveFK(
      Node tablenode,
      Node fksNode,
      Node fkNode,
      Map<String, List<ValidationsCodeStore>> warningcode,
      Map<String, List<String>> fkNameVsFKCols,
      List<String> refTableNames
   ) {
      int number = 1;
      String fkName = fkNode.getAttributes().getNamedItem("name").getNodeValue();
      String fkNewName = "";
      String refTableName = fkNode.getAttributes().getNamedItem("reference-table-name").getNodeValue();
      new ArrayList();

      for (int i = 0; i < fkNode.getAttributes().getLength(); i++) {
         if (fkNode.getAttributes().item(i).getNodeName().equals("isbidirectional")
            && (
               this.resolveEntireDDFile
                  || warningcode.containsKey(fkName) && warningcode.get(fkName).contains(ValidationsCodeStore.REMOVE_ISBIDIRECTIONAL_TAG_FROM_FK)
            )) {
            fkNode.getAttributes().removeNamedItem("isbidirectional");
         }
      }

      List<String> foreignKeyList = this.getFKColumns(fkNode, false);
      if (!fkNameVsFKCols.isEmpty()) {
         int ind = 0;

         for (String nameOFFK : fkNameVsFKCols.keySet()) {
            List<String> fkList = fkNameVsFKCols.get(nameOFFK);
            if (fkList.equals(foreignKeyList)
               && refTableNames.get(ind).equals(refTableName)
               && (this.resolveEntireDDFile || warningcode.containsKey(fkName) && warningcode.get(fkName).contains(ValidationsCodeStore.DUPLICATE_FOREIGN_KEY))
               )
             {
               fksNode.removeChild(fkNode);
               return;
            }

            refTableNames.add(refTableName);
            ind++;
         }
      }

      if (!fkNameVsFKCols.containsKey(fkName)) {
         if (fkName.equalsIgnoreCase(tablenode.getAttributes().getNamedItem("name").getNodeValue())) {
            String fkTabName = fkName + "_FK";
            boolean check = true;

            while (check) {
               if (!fkNameVsFKCols.containsKey(fkTabName)) {
                  check = false;
               } else {
                  fkTabName = fkTabName + "_" + number;
                  number++;
               }
            }

            if (this.resolveEntireDDFile
               || warningcode.containsKey(fkName) && warningcode.get(fkName).contains(ValidationsCodeStore.FOREIGN_KEY_NAME_TABLE_NAME)) {
               fkNode.getAttributes().getNamedItem("name").setNodeValue(fkTabName);
            }

            fkName = fkTabName;
         }

         fkNameVsFKCols.put(fkName, foreignKeyList);
         refTableNames.add(refTableName);
      } else {
         while (!fkNameVsFKCols.containsKey(fkNewName)) {
            fkNewName = fkName + "_" + number;
            number++;
            if (!fkNameVsFKCols.containsKey(fkNewName)) {
               fkNameVsFKCols.put(fkNewName, foreignKeyList);
               if (this.resolveEntireDDFile
                  || warningcode.containsKey(fkName) && warningcode.get(fkName).contains(ValidationsCodeStore.DUPLICATE_FOREIGN_KEY_NAMES)) {
                  fkNode.getAttributes().getNamedItem("name").setNodeValue(fkNewName);
               }

               refTableNames.add(refTableName);
            }
         }
      }
   }

   private void resolveForeignKeys(Node tablenode, Map<String, List<ValidationsCodeStore>> warningcode) {
      NodeList fkList = tablenode.getChildNodes();

      for (int fkIndex = 0; fkIndex < fkList.getLength(); fkIndex++) {
         Node fkTableNode = fkList.item(fkIndex);
         if (fkTableNode.getNodeName().equals("foreign-keys")) {
            NodeList fkNodeList = fkTableNode.getChildNodes();
            Map<String, List<String>> fkNameVsFKCols = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            List<String> refTableNames = new ArrayList<>();

            for (int fkNodeIndex = 0; fkNodeIndex < fkNodeList.getLength(); fkNodeIndex++) {
               Node fkNode = fkNodeList.item(fkNodeIndex);
               if (fkNode.getNodeName().equals("foreign-key")) {
                  this.resolveFK(tablenode, fkTableNode, fkNode, warningcode, fkNameVsFKCols, refTableNames);
               }
            }
         }

         NodeList fkListPresent = tablenode.getChildNodes();
         boolean flag = false;

         for (int remFKIndex = 0; remFKIndex < fkListPresent.getLength(); remFKIndex++) {
            Node remFK = fkListPresent.item(remFKIndex);
            if (remFK != null && remFK.getNodeName().equals("foreign-keys")) {
               NodeList ukNode = remFK.getChildNodes();

               for (int uk = 0; uk < ukNode.getLength(); uk++) {
                  if (ukNode.item(uk).getNodeName().equals("foreign-key")) {
                     flag = true;
                     break;
                  }
               }

               if (!flag) {
                  tablenode.removeChild(remFK);
               }
            }
         }
      }
   }

   private List<String> getFKColumns(Node fkNode, boolean getLocalColumnAlone) {
      List<String> fkList = new ArrayList<>();
      NodeList fkcolsList = fkNode.getChildNodes();

      for (int fkcolIndex = 0; fkcolIndex < fkcolsList.getLength(); fkcolIndex++) {
         Node fcolsNode = fkcolsList.item(fkcolIndex);
         if (fcolsNode.getNodeName().equals("fk-columns")) {
            NodeList fcolList = fcolsNode.getChildNodes();

            for (int fcolInd = 0; fcolInd < fcolList.getLength(); fcolInd++) {
               Node fcolNode = fcolList.item(fcolInd);
               if (fcolNode.getNodeName().equals("fk-column")) {
                  NodeList flocalcolList = fcolNode.getChildNodes();

                  for (int flInd = 0; flInd < flocalcolList.getLength(); flInd++) {
                     Node flocal = flocalcolList.item(flInd);
                     if (flocal.getNodeName().equals("fk-local-column")) {
                        fkList.add(flocal.getTextContent());
                     }

                     if (flocal.getNodeName().equals("fk-reference-column") && !getLocalColumnAlone) {
                        fkList.add(flocal.getTextContent());
                     }
                  }
               }
            }
         }
      }

      return fkList;
   }

   private void resolveUK(Node tableNode, Node ukkeysNode, Node ukNode, Map<String, List<ValidationsCodeStore>> code, Map<String, List<String>> ukNameVsUKCols) {
      String ukName = ukNode.getAttributes().getNamedItem("name").getNodeValue();
      String ukNewName = "";
      List<String> ukList = this.getUKColumns(ukNode, ukName, code);
      int number = 1;
      if (!ukNameVsUKCols.isEmpty()) {
         for (String nameOFUK : ukNameVsUKCols.keySet()) {
            List<String> uniqueList = ukNameVsUKCols.get(nameOFUK);
            if (uniqueList.equals(ukList)
               && (this.resolveEntireDDFile || code.containsKey(ukName) && code.get(ukName).contains(ValidationsCodeStore.DUPLICATE_UNIQUE_KEY))) {
               ukkeysNode.removeChild(ukNode);
               return;
            }
         }
      }

      if (!ukNameVsUKCols.containsKey(ukName)) {
         if ((this.resolveEntireDDFile || code.containsKey(ukName) && code.get(ukName).contains(ValidationsCodeStore.UNIQUE_TAG_IN_PKCOLUMN))
            && this.isUKEqualsPK(tableNode, ukNode)) {
            ukkeysNode.removeChild(ukNode);
            return;
         }

         if (ukName.equalsIgnoreCase(tableNode.getAttributes().getNamedItem("name").getNodeValue())) {
            String ukTabName = ukName + "_UK";
            boolean check = true;

            while (check) {
               if (!ukNameVsUKCols.containsKey(ukTabName)) {
                  check = false;
               } else {
                  ukTabName = ukTabName + "_" + number;
                  number++;
               }
            }

            if (this.resolveEntireDDFile || code.containsKey(ukName) && code.get(ukName).contains(ValidationsCodeStore.UNIQUE_KEY_NAME_TABLE_NAME)) {
               ukNode.getAttributes().getNamedItem("name").setNodeValue(ukTabName);
            }

            ukName = ukTabName;
         }

         ukNameVsUKCols.put(ukName, ukList);
      } else {
         while (!ukNameVsUKCols.containsKey(ukNewName)) {
            ukNewName = ukName + "_" + number;
            number++;
            if (!ukNameVsUKCols.containsKey(ukNewName)) {
               if ((this.resolveEntireDDFile || code.containsKey(ukName) && code.get(ukName).contains(ValidationsCodeStore.UNIQUE_TAG_IN_PKCOLUMN))
                  && this.isUKEqualsPK(tableNode, ukNode)) {
                  ukkeysNode.removeChild(ukNode);
                  return;
               }

               ukNameVsUKCols.put(ukNewName, ukList);
               if (this.resolveEntireDDFile || code.containsKey(ukName) && code.get(ukName).contains(ValidationsCodeStore.DUPLICATE_UNIQUE_KEY_NAMES)) {
                  ukNode.getAttributes().getNamedItem("name").setNodeValue(ukNewName);
               }
            }
         }
      }
   }

   private boolean isUKEqualsPK(Node tableNode, Node ukNode) {
      return this.getPKColumns(tableNode, null).equals(this.getUKColumns(ukNode, "", null));
   }

   private boolean isIDXEqualsPK(Node tabNode, Node idxNode) {
      return this.getPKColumns(tabNode, null).equals(this.getIndexColums(idxNode, "", null));
   }

   private boolean isIDXEqualsFK(Node tableNode, Node indexNode) {
      for (Node fkNode : this.getForeignKeys(tableNode)) {
         if (this.getIndexColums(indexNode, "", null).equals(this.getFKColumns(fkNode, true))) {
            return true;
         }
      }

      return false;
   }

   private boolean isIDXEqualsUK(Node tableNode, Node indexNode) {
      for (Node ukNode : this.getUniqueKeys(tableNode)) {
         if (this.getIndexColums(indexNode, "", null).equals(this.getUKColumns(ukNode, "", null))) {
            return true;
         }
      }

      return false;
   }

   private List<Node> getForeignKeys(Node tabNode) {
      NodeList fkList = tabNode.getChildNodes();
      List<Node> fks = new ArrayList<>();

      for (int fkIndex = 0; fkIndex < fkList.getLength(); fkIndex++) {
         Node fkTableNode = fkList.item(fkIndex);
         if (fkTableNode.getNodeName().equals("foreign-keys")) {
            NodeList fkNodeList = fkTableNode.getChildNodes();

            for (int fkNodeIndex = 0; fkNodeIndex < fkNodeList.getLength(); fkNodeIndex++) {
               Node fkNode = fkNodeList.item(fkNodeIndex);
               if (fkNode.getNodeName().equals("foreign-key")) {
                  fks.add(fkNode);
               }
            }
         }
      }

      return fks;
   }

   private List<Node> getUniqueKeys(Node tableNode) {
      NodeList ukList = tableNode.getChildNodes();
      List<Node> uks = new ArrayList<>();

      for (int ukIndex = 0; ukIndex < ukList.getLength(); ukIndex++) {
         Node ukTableNode = ukList.item(ukIndex);
         if (ukTableNode.getNodeName().equals("unique-keys")) {
            NodeList ukNodeList = ukTableNode.getChildNodes();

            for (int ukNodeIndex = 0; ukNodeIndex < ukNodeList.getLength(); ukNodeIndex++) {
               Node ukNode = ukNodeList.item(ukNodeIndex);
               if (ukNode.getNodeName().equals("unique-key")) {
                  uks.add(ukNode);
               }
            }
         }
      }

      return uks;
   }

   private List<String> getUKColumns(Node ukNode, String ukName, Map<String, List<ValidationsCodeStore>> code) {
      List<String> ukList = new ArrayList<>();
      NodeList ukcolList = ukNode.getChildNodes();

      for (int ukColIndex = 0; ukColIndex < ukcolList.getLength(); ukColIndex++) {
         Node ukColNode = ukcolList.item(ukColIndex);
         if (ukColNode.getNodeName().equals("unique-key-column")) {
            if (!ukList.contains(ukColNode.getTextContent())) {
               ukList.add(ukColNode.getTextContent());
            } else if (this.resolveEntireDDFile
               || code != null && code.containsKey(ukName) && code.get(ukName).contains(ValidationsCodeStore.DUPLICATE_COLUMNS_IN_UK)) {
               ukNode.removeChild(ukColNode);
            }
         }
      }

      return ukList;
   }

   private void resolveUniqueKeys(Node tableNode, Map<String, List<ValidationsCodeStore>> code) {
      NodeList ukList = tableNode.getChildNodes();
      boolean flag = false;

      for (int ukIndex = 0; ukIndex < ukList.getLength(); ukIndex++) {
         Node ukNode = ukList.item(ukIndex);
         if (ukNode.getNodeName().equals("unique-keys")) {
            Map<String, List<String>> ukNameVsUKCols = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            NodeList ukkeyList = ukNode.getChildNodes();

            for (int ukkeyIndex = 0; ukkeyIndex < ukkeyList.getLength(); ukkeyIndex++) {
               Node ukKeyNode = ukkeyList.item(ukkeyIndex);
               if (ukKeyNode.getNodeName().equals("unique-key")) {
                  this.resolveUK(tableNode, ukNode, ukKeyNode, code, ukNameVsUKCols);
               }
            }
         }
      }

      NodeList ukListPresent = tableNode.getChildNodes();

      for (int remUKIndex = 0; remUKIndex < ukListPresent.getLength(); remUKIndex++) {
         Node remUK = ukListPresent.item(remUKIndex);
         if (remUK != null && remUK.getNodeName().equals("unique-keys")) {
            NodeList ukNode = remUK.getChildNodes();

            for (int uk = 0; uk < ukNode.getLength(); uk++) {
               if (ukNode.item(uk).getNodeName().equals("unique-key")) {
                  flag = true;
                  break;
               }
            }

            if (!flag) {
               tableNode.removeChild(remUK);
            }
         }
      }
   }

   private void resolveIndex(
      Node tableNode, Node child, Node indexNode, Map<String, List<ValidationsCodeStore>> code, Map<String, List<String>> indexNameVsIndexCols
   ) {
      String indexName = indexNode.getAttributes().getNamedItem("name").getNodeValue();
      String indexNewName = "";
      int number = 1;
      List<String> indexNameList = this.getIndexColums(indexNode, indexName, code);
      if (!indexNameVsIndexCols.isEmpty()) {
         for (String nameOFIDX : indexNameVsIndexCols.keySet()) {
            List<String> indexList = indexNameVsIndexCols.get(nameOFIDX);
            if (indexList.equals(indexNameList)
               && (this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.DUP_IDXS))) {
               child.removeChild(indexNode);
               return;
            }
         }
      }

      if (!indexNameVsIndexCols.containsKey(indexName)) {
         if ((this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.IDX_SAME_AS_PK))
            && this.isIDXEqualsPK(tableNode, indexNode)) {
            child.removeChild(indexNode);
            return;
         }

         if ((this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.IDX_SAME_AS_FK))
            && this.isIDXEqualsFK(tableNode, indexNode)) {
            child.removeChild(indexNode);
            return;
         }

         if ((this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.IDX_SAME_AS_UK))
            && this.isIDXEqualsUK(tableNode, indexNode)) {
            child.removeChild(indexNode);
            return;
         }

         if (indexName.equalsIgnoreCase(tableNode.getAttributes().getNamedItem("name").getNodeValue())) {
            String idxTabName = indexName + "_IDX";
            boolean check = true;

            while (check) {
               if (!indexNameVsIndexCols.containsKey(idxTabName)) {
                  check = false;
               } else {
                  idxTabName = idxTabName + "_" + number;
                  number++;
               }
            }

            if (this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.INDEX_NAME_TABLE_NAME)) {
               indexNode.getAttributes().getNamedItem("name").setNodeValue(idxTabName);
            }

            indexName = idxTabName;
         }

         indexNameVsIndexCols.put(indexName, indexNameList);
      } else {
         while (!indexNameVsIndexCols.containsKey(indexNewName)) {
            indexNewName = indexName + "_" + number;
            number++;
            if (!indexNameVsIndexCols.containsKey(indexNewName)) {
               if ((this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.IDX_SAME_AS_PK))
                  && this.isIDXEqualsPK(tableNode, indexNode)) {
                  child.removeChild(indexNode);
                  return;
               }

               if ((this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.IDX_SAME_AS_FK))
                  && this.isIDXEqualsFK(tableNode, indexNode)) {
                  child.removeChild(indexNode);
                  return;
               }

               if ((this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.IDX_SAME_AS_UK))
                  && this.isIDXEqualsUK(tableNode, indexNode)) {
                  child.removeChild(indexNode);
                  return;
               }

               indexNameVsIndexCols.put(indexNewName, indexNameList);
               if (this.resolveEntireDDFile || code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.DUPLICATE_IDX_NAME)) {
                  indexNode.getAttributes().getNamedItem("name").setNodeValue(indexNewName);
               }
            }
         }
      }
   }

   private List<String> getIndexColums(Node indexNode, String indexName, Map<String, List<ValidationsCodeStore>> code) {
      List<String> indexColsList = new ArrayList<>();
      NodeList indexcolumnList = indexNode.getChildNodes();

      for (int m = 0; m < indexcolumnList.getLength(); m++) {
         Node indexColumn = indexcolumnList.item(m);
         if (indexColumn.getNodeName().equals("index-column")) {
            String text = indexColumn.getTextContent();
            if (!indexColsList.contains(text)) {
               indexColsList.add(text);
            } else if (this.resolveEntireDDFile
               || code != null && code.containsKey(indexName) && code.get(indexName).contains(ValidationsCodeStore.DUPLICATE_IDX_COLUMNS)) {
               indexNode.removeChild(indexColumn);
            }
         }
      }

      return indexColsList;
   }

   private void resolveIndexes(Node tableNode, Map<String, List<ValidationsCodeStore>> code) {
      NodeList childNodes = tableNode.getChildNodes();

      for (int j = 0; j < childNodes.getLength(); j++) {
         Node child = childNodes.item(j);
         if (child.getNodeName().equals("indexes")) {
            NodeList indexesList = child.getChildNodes();
            Map<String, List<String>> indexNameVsIndexCols = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

            for (int k = 0; k < indexesList.getLength(); k++) {
               Node indexNode = indexesList.item(k);
               if (indexNode.getNodeName().equals("index")) {
                  this.resolveIndex(tableNode, child, indexNode, code, indexNameVsIndexCols);
               }
            }
         }

         NodeList tabNodes = tableNode.getChildNodes();

         for (int index = 0; index < tabNodes.getLength(); index++) {
            Node indexesNode = tabNodes.item(index);
            if (indexesNode.getNodeName().equals("indexes")) {
               boolean flag = false;
               NodeList children = indexesNode.getChildNodes();

               for (int i = 0; i < children.getLength(); i++) {
                  if (children.item(i).getNodeName().equals("index")) {
                     flag = true;
                     break;
                  }
               }

               if (!flag) {
                  tableNode.removeChild(indexesNode);
               }
            }
         }
      }
   }

   private void resolveNullableTagForPKColumn(
      Node tablenode, Document document, List<String> columnName, Map<String, List<ValidationsCodeStore>> constraintVsWarningCode
   ) {
      NodeList columnsList = tablenode.getChildNodes();
      Node uvgNode = null;

      for (int colIndex = 0; colIndex < columnsList.getLength(); colIndex++) {
         Node columns = columnsList.item(colIndex);
         if (columns.getNodeName().equals("columns")) {
            NodeList colList = columns.getChildNodes();

            for (int column = 0; column < colList.getLength(); column++) {
               Node col = colList.item(column);
               boolean flag = false;
               if (col.getNodeName().equals("column")
                  && columnName.contains(col.getAttributes().getNamedItem("name").getNodeValue())
                  && (
                     this.resolveEntireDDFile
                        || constraintVsWarningCode.containsKey(col.getAttributes().getNamedItem("name").getNodeValue())
                           && constraintVsWarningCode.get(col.getAttributes().getNamedItem("name").getNodeValue())
                              .contains(ValidationsCodeStore.NO_NULLABLE_TAG)
                  )) {
                  NodeList childList = col.getChildNodes();

                  for (int ch = 0; ch < childList.getLength(); ch++) {
                     Node nullable = childList.item(ch);
                     if (nullable.getNodeName().equals("nullable")) {
                        String text = nullable.getTextContent();
                        if (text != null) {
                           if (text.equalsIgnoreCase("true") || text.isEmpty() || text.trim().equals("")) {
                              nullable.setTextContent("false");
                           }
                        } else {
                           nullable.setTextContent("false");
                        }

                        flag = true;
                     }

                     if (nullable.getNodeName().equals("unique")) {
                        uvgNode = nullable;
                        break;
                     }

                     if (nullable.getNodeName().equals("allowed-values")) {
                        uvgNode = nullable;
                        break;
                     }

                     if (nullable.getNodeName().equals("uniquevalue-generation")) {
                        uvgNode = nullable;
                        break;
                     }
                  }

                  if (!flag) {
                     Element nullableElement = document.createElement("nullable");
                     nullableElement.appendChild(document.createTextNode("false"));
                     col.insertBefore(nullableElement, uvgNode);
                  }
               }
            }
         }
      }
   }

   public void fixWarnings(String tableName, Map<String, List<ValidationsCodeStore>> constraintVsWarningCode, boolean callTransformer) throws Exception {
      try {
         if (this.tableMap.isEmpty()) {
            throw new Exception("Data-Dictionary xml file not given.Kindly provide a valid Data-Dictionary xml file.");
         }

         Node table = this.tableMap.get(tableName);
         NodeList colList = table.getChildNodes();

         for (int colsIndex = 0; colsIndex < colList.getLength(); colsIndex++) {
            Node columns = colList.item(colsIndex);
            if (columns.getNodeName().equals("columns")) {
               NodeList column = columns.getChildNodes();

               for (int colInd = 0; colInd < column.getLength(); colInd++) {
                  Node col = column.item(colInd);
                  if (col.getNodeName().equals("column")
                     && (this.resolveEntireDDFile || constraintVsWarningCode.containsKey(col.getAttributes().getNamedItem("name").getNodeValue()))) {
                     NodeList childNodesList = col.getChildNodes();
                     String dataType = "";
                     String colName = col.getAttributes().getNamedItem("name").getNodeValue();
                     int maxsize = 0;

                     for (int chInd = 0; chInd < childNodesList.getLength(); chInd++) {
                        Node chNod = childNodesList.item(chInd);
                        if (chNod.getNodeName().equals("data-type")) {
                           dataType = chNod.getTextContent();
                        }

                        if (chNod.getNodeName().equals("max-size") && chNod.getTextContent() != null && !chNod.getTextContent().isEmpty()) {
                           maxsize = Integer.parseInt(chNod.getTextContent());
                        }

                        if (chNod.getNodeName().equals("precision")
                           && !dataType.equals("DECIMAL")
                           && !dataType.equals("FLOAT")
                           && !dataType.equals("DOUBLE")
                           && (
                              this.resolveEntireDDFile
                                 || constraintVsWarningCode.get(colName).contains(ValidationsCodeStore.PRECISION_TAG_ONLY_IN_DEC_DOUB_COL)
                           )) {
                           col.removeChild(chNod);
                        }

                        if (chNod.getNodeName().equals("default-value")
                           && (this.resolveEntireDDFile || constraintVsWarningCode.get(colName).contains(ValidationsCodeStore.DONT_SET_DEFAULT_VALUE))) {
                           String regex = chNod.getTextContent();
                           if (regex != null
                              && (regex.isEmpty() || !regex.matches("^-?\\d*(\\.\\d+)?$"))
                              && (
                                 dataType.equals("INTEGER")
                                    || dataType.equals("TINYINT")
                                    || dataType.equals("BIGINT")
                                    || dataType.equals("FLOAT")
                                    || dataType.equals("DECIMAL")
                                    || dataType.equals("DOUBLE")
                              )) {
                              col.removeChild(chNod);
                           }

                           if (dataType.equals("BLOB") || dataType.equals("SBLOB")) {
                              col.removeChild(chNod);
                           }

                           if ((dataType.equals("CHAR") || dataType.equals("NCHAR")) && (maxsize < 0 || maxsize > 255)) {
                              col.removeChild(chNod);
                           }
                        }

                        if ("unique".equals(chNod.getNodeName())
                           && chNod.getTextContent().equalsIgnoreCase("true")
                           && (this.resolveEntireDDFile || constraintVsWarningCode.get(colName).contains(ValidationsCodeStore.UNIQUE_TAG_IN_COLUMN_USE_UK))) {
                           col.removeChild(chNod);
                           if (!this.isColumnInUKORPK(colName, table)
                              && !dataType.equals("BLOB")
                              && !dataType.equals("SBLOB")
                              && !dataType.equals("SCHAR")
                              && maxsize >= 0
                              && maxsize <= 255) {
                              this.addUniqueKeyTag(this.document, colName, table);
                           }
                        }

                        if ("unique".equals(chNod.getNodeName())
                           && chNod.getTextContent().equalsIgnoreCase("false")
                           && (this.resolveEntireDDFile || constraintVsWarningCode.get(colName).contains(ValidationsCodeStore.UNIQUE_TAG_IN_COLUMN_USE_UK))) {
                           col.removeChild(chNod);
                        }

                        if ("unique".equals(chNod.getNodeName())
                           && (chNod.getTextContent() == null || chNod.getTextContent().isEmpty())
                           && (this.resolveEntireDDFile || constraintVsWarningCode.get(colName).contains(ValidationsCodeStore.UNIQUE_TAG_IN_COLUMN_USE_UK))) {
                           col.removeChild(chNod);
                        }
                     }
                  }
               }
            }

            if (columns.getNodeName().equals("primary-key")) {
               List<String> pkColList = new ArrayList<>();
               String primaryKeyName = columns.getAttributes().getNamedItem("name").getNodeValue();
               if ((
                     this.resolveEntireDDFile
                        || constraintVsWarningCode.containsKey(primaryKeyName)
                           && constraintVsWarningCode.get(primaryKeyName).contains(ValidationsCodeStore.PRIMARY_KEY_NAME_TABLE_NAME)
                  )
                  && columns.getAttributes().getNamedItem("name").getNodeValue().equalsIgnoreCase(tableName)) {
                  columns.getAttributes().getNamedItem("name").setNodeValue(tableName + "_PK");
               }

               if (this.resolveEntireDDFile
                  || constraintVsWarningCode.containsKey(primaryKeyName)
                     && constraintVsWarningCode.get(primaryKeyName).contains(ValidationsCodeStore.PRIMARY_KEY_NAME_DUP_COLS)) {
                  pkColList = this.getPKColumns(columns, ValidationsCodeStore.PRIMARY_KEY_NAME_DUP_COLS);
               }

               this.resolveNullableTagForPKColumn(
                  table, this.document, !pkColList.isEmpty() ? pkColList : this.getPKColumns(columns, null), constraintVsWarningCode
               );
            }

            if (columns.getNodeName().equals("foreign-keys")) {
               this.resolveForeignKeys(table, constraintVsWarningCode);
            }

            if (columns.getNodeName().equals("unique-keys")) {
               this.resolveUniqueKeys(table, constraintVsWarningCode);
            }

            if (columns.getNodeName().equals("indexes")) {
               this.resolveIndexes(table, constraintVsWarningCode);
            }
         }

         if (callTransformer) {
            this.callTransformer();
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
      }
   }

   public void fixWarnings() throws Exception {
      if (this.tableMap.isEmpty()) {
         throw new Exception("Data-Dictionary xml file not given.Kindly provide a valid Data-Dictionary xml file.");
      } else {
         this.resolveEntireDDFile = true;

         for (String tableName : this.tableMap.keySet()) {
            this.fixWarnings(tableName, null, false);
         }

         this.callTransformer();
      }
   }
}
