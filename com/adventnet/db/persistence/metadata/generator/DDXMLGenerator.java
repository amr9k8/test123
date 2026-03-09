package com.adventnet.db.persistence.metadata.generator;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.zoho.mickey.api.TransformerFactoryUtil;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class DDXMLGenerator {
   private DDXMLGenerator() {
   }

   private static Element insertDDTag(Document document, String ddname, String desc) {
      Element ddtag = document.createElement("data-dictionary");
      ddtag.setAttribute("name", ddname);
      document.appendChild(ddtag);
      if (desc != null) {
         Element property = document.createElement("description");
         ddtag.appendChild(property);
         Node propvalue = document.createTextNode(desc);
         property.appendChild(propvalue);
      }

      return ddtag;
   }

   private static Element insertTableTag(Document document, Element parent, String tablename, String desc) {
      Element tabletag = document.createElement("table");
      tabletag.setAttribute("name", tablename);
      parent.appendChild(tabletag);
      if (desc != null) {
         Element property = document.createElement("description");
         tabletag.appendChild(property);
         Node propvalue = document.createTextNode(desc);
         property.appendChild(propvalue);
      }

      return tabletag;
   }

   private static Element insertColumnsTag(Document document, Element parent) {
      Element columnstag = document.createElement("columns");
      parent.appendChild(columnstag);
      return columnstag;
   }

   private static Element insertColumnTag(Document document, Element parent, String colname, String desc) {
      Element columnChild = document.createElement("column");
      columnChild.setAttribute("name", colname);
      parent.appendChild(columnChild);
      if (desc != null) {
         Element property = document.createElement("description");
         columnChild.appendChild(property);
         Node propvalue = document.createTextNode(desc);
         property.appendChild(propvalue);
      }

      return columnChild;
   }

   private static void insertColumnPropertyTags(Document document, Node parent, Hashtable colprops) {
      int flag = 0;
      Element property = document.createElement("data-type");
      parent.appendChild(property);
      Node propvalue = document.createTextNode(colprops.get("data-type").toString());
      property.appendChild(propvalue);
      int maxSize = new Integer(colprops.get("max-size").toString());
      if (maxSize > 0 || maxSize == -1) {
         property = document.createElement("max-size");
         parent.appendChild(property);
         propvalue = document.createTextNode(colprops.get("max-size").toString());
         property.appendChild(propvalue);
      }

      if (new Integer(colprops.get("precision").toString()) > 0) {
         property = document.createElement("precision");
         parent.appendChild(property);
         propvalue = document.createTextNode(colprops.get("precision").toString());
         property.appendChild(propvalue);
      }

      if (colprops.get("default-value") != null) {
         property = document.createElement("default-value");
         parent.appendChild(property);
         propvalue = document.createTextNode(colprops.get("default-value").toString());
         property.appendChild(propvalue);
      }

      if (colprops.get("nullable").toString().equals("false")) {
         property = document.createElement("nullable");
         parent.appendChild(property);
         String value = "false";
         propvalue = document.createTextNode(String.valueOf(value));
         property.appendChild(propvalue);
      }

      Element allvalue = null;
      if (colprops.get("from") != null && colprops.get("to") != null) {
         int var11 = true;
         allvalue = document.createElement("allowed-values");
         parent.appendChild(allvalue);
         property = document.createElement("from");
         allvalue.appendChild(property);
         propvalue = document.createTextNode(colprops.get("from").toString());
         property.appendChild(propvalue);
         property = document.createElement("to");
         allvalue.appendChild(property);
         propvalue = document.createTextNode(colprops.get("to").toString());
         property.appendChild(propvalue);
      }

      List allValuesList = (List)colprops.get("allowedvalues");
      if (allValuesList != null) {
         allvalue = document.createElement("allowed-values");
         parent.appendChild(allvalue);
         Iterator allValIterator = allValuesList.iterator();

         while (allValIterator.hasNext()) {
            property = document.createElement("value");
            allvalue.appendChild(property);
            propvalue = document.createTextNode(allValIterator.next().toString());
            property.appendChild(propvalue);
         }
      }

      if (colprops.get("pattern") != null) {
         property = document.createElement("allowed-values");
         parent.appendChild(property);
         allvalue = document.createElement("pattern");
         property.appendChild(allvalue);
         propvalue = document.createTextNode(colprops.get("pattern").toString());
         allvalue.appendChild(propvalue);
      }

      if (colprops.get("generator") != null) {
         Element uniquegen = document.createElement("uniquevalue-generation");
         parent.appendChild(uniquegen);
         property = document.createElement("generator-name");
         uniquegen.appendChild(property);
         propvalue = document.createTextNode(colprops.get("generator").toString());
         property.appendChild(propvalue);
      }
   }

   private static void insertPKDefinitionTag(Document document, Element parent, List pkdata) {
      Element pktag = document.createElement("primary-key");
      pktag.setAttribute("name", pkdata.get(0).toString());
      parent.appendChild(pktag);

      for (int i = 1; i < pkdata.size(); i++) {
         Element pkcolname = document.createElement("primary-key-column");
         pktag.appendChild(pkcolname);
         Node propvalue = document.createTextNode(pkdata.get(i).toString());
         pkcolname.appendChild(propvalue);
      }
   }

   private static Element insertFKKeysTag(Document document, Element parent) {
      Element fkkeytag = document.createElement("foreign-keys");
      parent.appendChild(fkkeytag);
      return fkkeytag;
   }

   private static Element insertFKDefinitionTag(Document document, Element parent, List fkdata) {
      Element fktag = document.createElement("foreign-key");
      fktag.setAttribute("name", fkdata.get(0).toString());
      fktag.setAttribute("reference-table-name", fkdata.get(1).toString());
      if (fkdata.get(2).toString().equals("true")) {
         fktag.setAttribute("isbidirectional", fkdata.get(2).toString());
      }

      parent.appendChild(fktag);
      return fktag;
   }

   private static void insertFKColumnDefinitionTag(Document document, Element parent, List fkcoldata) {
      Element fkcolstag = document.createElement("fk-columns");
      parent.appendChild(fkcolstag);

      for (int i = 0; i < fkcoldata.size(); i += 2) {
         Element fkcol = document.createElement("fk-column");
         fkcolstag.appendChild(fkcol);
         Element localcol = document.createElement("fk-local-column");
         fkcol.appendChild(localcol);
         Node propvalue = document.createTextNode(fkcoldata.get(i).toString());
         localcol.appendChild(propvalue);
         localcol = document.createElement("fk-reference-column");
         fkcol.appendChild(localcol);
         propvalue = document.createTextNode(fkcoldata.get(i + 1).toString());
         localcol.appendChild(propvalue);
      }
   }

   private static void insertFKConstraintTag(Document document, Element parent, String const_name) {
      Element fkconst_tag = document.createElement("fk-constraints");
      parent.appendChild(fkconst_tag);
      Node propvalue = document.createTextNode(const_name);
      fkconst_tag.appendChild(propvalue);
   }

   private static Element insertUniqueKeysTag(Document document, Element parent) {
      Element unqkeytag = document.createElement("unique-keys");
      parent.appendChild(unqkeytag);
      return unqkeytag;
   }

   private static Element insertUniqueKeyDefinitionTag(Document document, Element parent, String name) {
      Element unqtag = document.createElement("unique-key");
      unqtag.setAttribute("name", name);
      parent.appendChild(unqtag);
      return unqtag;
   }

   private static void insertUniqueColTags(Document document, Element parent, List unqcolnames) {
      for (int i = 0; i < unqcolnames.size(); i++) {
         Element unqcol = document.createElement("unique-key-column");
         parent.appendChild(unqcol);
         Node propvalue = document.createTextNode(unqcolnames.get(i).toString());
         unqcol.appendChild(propvalue);
      }
   }

   public static void deleteBlankNodes(Element ele) {
      if (ele.hasChildNodes()) {
         NodeList nodeList = ele.getChildNodes();

         for (int i = nodeList.getLength() - 1; i >= 0; i--) {
            Node node = nodeList.item(i);
            if (node.getNodeType() == 3) {
               if (node.getNodeValue() == null) {
                  ele.removeChild(node);
               } else if (node.getNodeValue().trim().equals("")) {
                  ele.removeChild(node);
               }
            } else if (node.hasChildNodes()) {
               Element elt = (Element)node;
               deleteBlankNodes(elt);
            }
         }
      }
   }

   public static void insertTableTag(Document document, Element root, TableDefinition td) {
      String desc = null;
      String tabname = td.getTableName();
      if (td.getDescription() != null) {
         desc = td.getDescription();
      }

      Element tabletag = insertTableTag(document, root, tabname, desc);
      Element parenttag = tabletag;
      Element tag = insertColumnsTag(document, tabletag);
      List list = td.getColumnNames();

      for (int j = 0; j < list.size(); j++) {
         Hashtable colprops = new Hashtable();
         ColumnDefinition cd = td.getColumnDefinitionByName(list.get(j).toString());
         desc = null;
         if (cd.getDescription() != null) {
            desc = cd.getDescription();
         }

         parenttag = insertColumnTag(document, tag, list.get(j).toString(), desc);
         colprops.put("data-type", cd.getDataType());
         colprops.put("max-size", String.valueOf(cd.getMaxLength()));
         colprops.put("precision", String.valueOf(cd.getPrecision()));
         colprops.put("nullable", String.valueOf(cd.isNullable()));
         colprops.put("unique", String.valueOf(cd.isUnique()));
         if (cd.getUniqueValueGeneration() != null) {
            UniqueValueGeneration uv = cd.getUniqueValueGeneration();
            colprops.put("generator", uv.getGeneratorName());
         }

         if (cd.getDefaultValue() != null) {
            colprops.put("default-value", cd.getDefaultValue());
         }

         if (cd.getAllowedValues() != null) {
            AllowedValues alv = cd.getAllowedValues();
            if (alv.getFromVal() != null) {
               colprops.put("from", alv.getFromVal());
            }

            if (alv.getToVal() != null) {
               colprops.put("to", alv.getToVal());
            }

            if (alv.getValueList() != null) {
               List values = alv.getValueList();
               colprops.put("allowedvalues", values);
            }

            if (alv.getPattern() != null) {
               colprops.put("pattern", alv.getPattern());
            }
         }

         insertColumnPropertyTags(document, parenttag, colprops);
      }

      PrimaryKeyDefinition pk = td.getPrimaryKey();
      if (pk != null) {
         List pkList = new ArrayList();
         pkList.add(pk.getName());
         List pkcols = pk.getColumnList();

         for (int m = 0; m < pkcols.size(); m++) {
            pkList.add(pkcols.get(m));
         }

         insertPKDefinitionTag(document, tabletag, pkList);
      }

      list = td.getForeignKeyList();
      if (list != null) {
         if (list.size() > 0) {
            parenttag = insertFKKeysTag(document, tabletag);
         }

         for (int j = 0; j < list.size(); j++) {
            ForeignKeyDefinition fkd = (ForeignKeyDefinition)list.get(j);
            List fkdeflist = new ArrayList();
            fkdeflist.add(fkd.getName());
            fkdeflist.add(fkd.getMasterTableName());
            fkdeflist.add(String.valueOf(fkd.isBidirectional()));
            tag = insertFKDefinitionTag(document, parenttag, fkdeflist);
            List fkcolumns = fkd.getForeignKeyColumns();
            fkdeflist = new ArrayList();

            for (int m = 0; m < fkcolumns.size(); m++) {
               ForeignKeyColumnDefinition ff = (ForeignKeyColumnDefinition)fkcolumns.get(m);
               ColumnDefinition col = ff.getLocalColumnDefinition();
               String localcolumn = col.getColumnName();
               col = ff.getReferencedColumnDefinition();
               String refcolumn = col.getColumnName();
               fkdeflist.add(localcolumn);
               fkdeflist.add(refcolumn);
            }

            insertFKColumnDefinitionTag(document, tag, fkdeflist);
            int constraint = fkd.getConstraints();
            String constname = null;
            switch (constraint) {
               case 0:
                  constname = "ON-DELETE-RESTRICT";
                  break;
               case 1:
                  constname = "ON-DELETE-CASCADE";
                  break;
               case 2:
                  constname = "ON-DELETE-SET-NULL";
                  break;
               case 3:
                  constname = "ON-DELETE-SET-DEFAULT";
            }

            insertFKConstraintTag(document, tag, constname);
         }
      }

      list = td.getUniqueKeys();
      if (list != null && !list.isEmpty()) {
         parenttag = insertUniqueKeysTag(document, tabletag);

         for (int k = 0; k < list.size(); k++) {
            UniqueKeyDefinition unq = (UniqueKeyDefinition)list.get(k);
            tag = insertUniqueKeyDefinitionTag(document, parenttag, unq.getName());
            List collist = unq.getColumns();
            insertUniqueColTags(document, tag, collist);
         }
      }

      list = td.getIndexes();
      if (list != null && !list.isEmpty()) {
         parenttag = insertIndexKeysTag(document, tabletag);

         for (int k = 0; k < list.size(); k++) {
            IndexDefinition idxDef = (IndexDefinition)list.get(k);
            tag = insertIndexKeyDefinitionTag(document, parenttag, idxDef.getName());
            List collist = idxDef.getColumns();
            insertIndexColTags(document, tag, collist);
         }
      }
   }

   public static Document getDocumentForDD(DataDictionary dd) throws DDXMLGeneratorException, MetaDataException {
      if (null == dd) {
         throw new IllegalArgumentException("Data Dictionary provided is null!!!, Hence Document object cannot be created.");
      } else {
         Document document = null;
         DocumentBuilder builder = null;

         try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            builder = factory.newDocumentBuilder();
            document = builder.newDocument();
            Element root = insertDDTag(document, dd.getName(), dd.getDescription());
            List tablenames = dd.getTableDefinitions();

            for (int i = 0; i < tablenames.size(); i++) {
               insertTableTag(document, root, (TableDefinition)tablenames.get(i));
            }

            document.getDocumentElement().normalize();
            return document;
         } catch (ParserConfigurationException var7) {
            throw new DDXMLGeneratorException(getExceptionMessage(var7), var7);
         } catch (Exception var8) {
            throw new MetaDataException("Exception occured while converting DD to Xml", var8);
         }
      }
   }

   private static Element insertIndexKeysTag(Document document, Element parent) {
      Element indextag = document.createElement("indexes");
      parent.appendChild(indextag);
      return indextag;
   }

   private static Element insertIndexKeyDefinitionTag(Document document, Element parent, String idxName) {
      Element idxtag = document.createElement("index");
      idxtag.setAttribute("name", idxName);
      parent.appendChild(idxtag);
      return idxtag;
   }

   private static void insertIndexColTags(Document document, Element parent, List idxcolnames) {
      for (int i = 0; i < idxcolnames.size(); i++) {
         Element idxcol = document.createElement("index-column");
         parent.appendChild(idxcol);
         Node propvalue = document.createTextNode(idxcolnames.get(i).toString());
         idxcol.appendChild(propvalue);
      }
   }

   public static void writeToStream(OutputStream outputStream, Document doc) throws TransformerConfigurationException, TransformerException {
      if (doc != null) {
         TransformerFactory tfac = TransformerFactoryUtil.newInstance();
         tfac.setAttribute("indent-number", new Integer(4));
         Transformer tf = tfac.newTransformer();
         tf.setOutputProperty("indent", "yes");
         tf.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
         tf.setOutputProperty("doctype-system", "data-dictionary.dtd");
         deleteBlankNodes(doc.getDocumentElement());
         DOMSource doms = new DOMSource(doc);
         StreamResult stream = new StreamResult(outputStream);
         tf.transform(doms, stream);
      }
   }

   public static void writeToStream(String fileNameWithFullPath, Document doc) throws TransformerConfigurationException, TransformerException, IOException {
      if (doc != null) {
         deleteBlankNodes(doc.getDocumentElement());
         NodeList nodelist = doc.getElementsByTagName("data-dictionary");
         StringBuffer strBuf = new StringBuffer();
         Element rootEl = doc.getDocumentElement();
         NodeList nl = rootEl.getChildNodes();
         int n = nl.getLength();

         for (int i = 0; i < nl.getLength(); i++) {
            Node childNode = nl.item(i);
            if (childNode.getNodeType() == 1) {
               TransformerFactory tfac = TransformerFactoryUtil.newInstance();
               tfac.setAttribute("indent-number", new Integer(4));
               Transformer tf = tfac.newTransformer();
               Properties prop = new Properties();
               prop.setProperty("indent", "yes");
               prop.setProperty("method", "xml");
               prop.put("{http://xml.apache.org/xslt}indent-amount", "4");
               tf.setOutputProperties(prop);
               if (i == 0) {
                  tf.setOutputProperty("doctype-system", "data-dictionary.dtd");
               } else {
                  tf.setOutputProperty("omit-xml-declaration", "yes");
               }

               ByteArrayOutputStream byteStream = new ByteArrayOutputStream();

               try {
                  tf.transform(new DOMSource(childNode), new StreamResult(new OutputStreamWriter(byteStream)));
               } finally {
                  byteStream.close();
               }

               strBuf.append(byteStream.toString());
               if (i == 0) {
                  strBuf = new StringBuffer(strBuf.toString().replaceFirst("<!DOCTYPE table SYSTEM", "<!DOCTYPE data-dictionary SYSTEM"));
                  int index = strBuf.indexOf("<table");
                  if (index != -1) {
                     String ddtag = "<data-dictionary name=\"" + nodelist.item(0).getAttributes().getNamedItem("name").getNodeValue() + "\">\n";
                     strBuf = new StringBuffer(strBuf.substring(0, index) + ddtag + strBuf.substring(index));
                  }
               }

               strBuf.append("\n\n");
            }
         }

         strBuf.append("</data-dictionary>");
         new File(fileNameWithFullPath).delete();
         RandomAccessFile rd = new RandomAccessFile(fileNameWithFullPath, "rw");
         rd.write(strBuf.toString().getBytes());
         rd.close();
      }
   }

   public static void generateDD(DataDictionary dd) throws DDXMLGeneratorException, MetaDataException {
      String url = dd.getURL();
      if (url != null && !url.trim().equals("")) {
         generateDD(dd, url);
      } else {
         throw new MetaDataException("URL cannot be null/empty");
      }
   }

   public static void generateDD(DataDictionary dd, String fileNameWithFullPath) throws DDXMLGeneratorException, MetaDataException {
      try {
         Document document = getDocumentForDD(dd);
         writeToStream(fileNameWithFullPath, document);
      } catch (TransformerConfigurationException var3) {
         throw new DDXMLGeneratorException(getExceptionMessage(var3), var3);
      } catch (TransformerException var4) {
         throw new DDXMLGeneratorException(getExceptionMessage(var4), var4);
      } catch (Exception var5) {
         throw new MetaDataException("Exception occured while converting DD to Xml", var5);
      }
   }

   private static String getExceptionMessage(Exception e) {
      return DDXMLGeneratorException.getErrorCode(e) + ": " + e.getMessage();
   }

   public static void generateDD(DataDictionary dd, OutputStream outputStream) throws DDXMLGeneratorException, MetaDataException {
      try {
         Document document = getDocumentForDD(dd);
         writeToStream(outputStream, document);
      } catch (TransformerConfigurationException var3) {
         throw new DDXMLGeneratorException(getExceptionMessage(var3), var3);
      } catch (TransformerException var4) {
         throw new DDXMLGeneratorException(getExceptionMessage(var4), var4);
      } catch (Exception var5) {
         throw new MetaDataException("Exception occured while converting DD to Xml", var5);
      }
   }
}
