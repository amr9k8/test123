package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.zoho.conf.Configuration;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;

public class Do2XmlConverter {
   private static final String CLASS_NAME = Do2XmlConverter.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);

   public static void transform(DataObject data, OutputStream os, String root, boolean carryOverGeneratedValues, String xmlVersion) {
      Do2XmlConverter doXml = new Do2XmlConverter();
      Do2XmlConverter.DoXmlProps props = doXml.new DoXmlProps();
      props.setCarryOverGeneratedValues(carryOverGeneratedValues);
      props.setRoot(root);
      props.setXmlVersion(xmlVersion);
      transform(data, os, props);
   }

   public static void transform(DataObject data, OutputStream os, Do2XmlConverter.DoXmlProps props) {
      LOGGER.entering(CLASS_NAME, "transform", new Object[]{data});
      ParentChildrenMap pcm = null;
      Element result = null;
      String encodingString = props.getEncodingString();
      String xmlVersion = props.getXmlVersion();
      String root = props.getRoot();
      boolean carryOverGeneratedValues = props.getCarryOverGeneratedValues();
      boolean handleEnDecryption = props.isHandleEnDecryption();

      try {
         result = getXmlFromDO(data, root, carryOverGeneratedValues, null, true, handleEnDecryption);
         XmlWriter writer = new XmlWriter();
         writer.setXmlVersion(xmlVersion);
         writer.write(result, os, encodingString);
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static void transform(DataObject data, String absoluteFilePath) throws Do2XmlConverterException {
      transform(data, absoluteFilePath, false, null, true);
   }

   public static void transform(DataObject data, String absoluteFilePath, boolean carryOverGeneratedValues) throws Do2XmlConverterException {
      transform(data, absoluteFilePath, carryOverGeneratedValues, null, true);
   }

   public static void transform(DataObject data, String absoluteFilePath, Map uvhMap) throws Do2XmlConverterException {
      transform(data, absoluteFilePath, false, uvhMap, true);
   }

   public static void transform(DataObject data, String absoluteFilePath, boolean carryOverGeneratedValues, Map uvhMap, boolean useDynamicValueHandlers) throws Do2XmlConverterException {
      transform(data, absoluteFilePath, carryOverGeneratedValues, uvhMap, useDynamicValueHandlers, null);
   }

   public static void transform(
      DataObject data, String absoluteFilePath, boolean carryOverGeneratedValues, Map uvhMap, boolean useDynamicValueHandlers, String encodingString
   ) throws Do2XmlConverterException {
      LOGGER.entering(CLASS_NAME, "transform", new Object[]{data, absoluteFilePath});
      FileOutputStream fos = null;

      try {
         File file = new File(absoluteFilePath);
         String fileName = file.getName();
         int index = fileName.lastIndexOf(".xml");
         if (index < 0) {
            index = fileName.lastIndexOf(".");
         }

         index = index > 0 ? index : fileName.length() - 1;
         fileName = fileName.substring(0, index);
         fos = new FileOutputStream(file);
         transform(data, fos, fileName, carryOverGeneratedValues, uvhMap, useDynamicValueHandlers, encodingString);
      } catch (IOException var17) {
         LOGGER.log(Level.SEVERE, "Exception occured during XML transformation ", (Throwable)var17);
         throw new Do2XmlConverterException(var17);
      } finally {
         LOGGER.exiting(CLASS_NAME, "transform");
         if (fos != null) {
            try {
               fos.close();
            } catch (Exception var16) {
               LOGGER.log(Level.WARNING, "Exception occured during close the FileOutputStream");
               var16.printStackTrace();
            }
         }
      }
   }

   public static void transform(DataObject data, OutputStream os, String root) throws Do2XmlConverterException {
      transform(data, os, root, false);
   }

   public static void transform(DataObject data, OutputStream os, String root, boolean carryOverGeneratedValues) throws Do2XmlConverterException {
      transform(data, os, root, carryOverGeneratedValues, null, true, null);
   }

   public static void transform(
      DataObject data, OutputStream os, String root, boolean carryOverGeneratedValues, Map uvhMap, boolean useDynamicValueHandlers, String encodingString
   ) throws Do2XmlConverterException {
      LOGGER.entering(CLASS_NAME, "transform", new Object[]{data});
      Element result = null;

      try {
         result = getXmlFromDO(data, root, carryOverGeneratedValues, uvhMap, useDynamicValueHandlers);
         XmlWriter writer = new XmlWriter();
         writer.write(result, os, encodingString);
      } catch (Throwable var12) {
         LOGGER.log(Level.SEVERE, "", var12);
         throw new Do2XmlConverterException(var12);
      } finally {
         LOGGER.exiting(CLASS_NAME, "transform");
      }
   }

   public static Element getXmlFromDO(DataObject data, String root, boolean carryOverGeneratedValues) throws Exception {
      return getXmlFromDO(data, root, carryOverGeneratedValues, null);
   }

   public static Element getXmlFromDO(DataObject data, String root, boolean carryOverGeneratedValues, Map uvhMap) throws Exception {
      return getXmlFromDO(data, root, carryOverGeneratedValues, null, true);
   }

   public static Element getXmlFromDO(DataObject data, String root, boolean carryOverGeneratedValues, Map uvhMap, boolean useDynamicValueHandlers) throws Exception {
      return getXmlFromDO(data, root, carryOverGeneratedValues, uvhMap, useDynamicValueHandlers, false);
   }

   private static Element getXmlFromDO(
      DataObject data, String root, boolean carryOverGeneratedValues, Map uvhMap, boolean useDynamicValueHandlers, boolean handleEnDecryption
   ) throws Exception {
      LOGGER.entering(CLASS_NAME, "transform", new Object[]{data});
      ParentChildrenMap pcm = null;
      Element result = null;
      List tableNames = PersistenceUtil.sortTables(data.getTableNames());
      boolean swap_parent_child = true;
      XmlFormatBuilder builder = new XmlFormatBuilder(swap_parent_child);
      pcm = builder.createFormat(tableNames, root);
      LOGGER.log(Level.FINEST, "XML Format:{0}", pcm);
      XmlCreator creator = new XmlCreator();
      creator.setCarryOverGeneratedValues(carryOverGeneratedValues);
      creator.setUVHMap(uvhMap);
      creator.setUseDVH(useDynamicValueHandlers);
      creator.handleEnDecryption(handleEnDecryption);
      return creator.createElement(data, pcm);
   }

   public static void setDOMHander(DOMHandler newDOMHandler) {
      XmlCreator.domHandler = newDOMHandler;
   }

   public static Map getUVHMap(Long confFileID) throws DataAccessException {
      Map uvhMap = new HashMap(5);
      DataObject uvhValuesDO = DataAccess.get("UVHValues", new Criteria(new Column("UVHValues", "FILEID"), confFileID, 0));
      Iterator iterator = uvhValuesDO.getRows(null);
      if (!iterator.hasNext()) {
         return null;
      } else {
         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String tableName = (String)row.get("TABLE_NAME");
            String colName = (String)row.get("COLUMN_NAME");
            Long genValue = (Long)row.get(4);
            String pattern = (String)row.get(3);
            String key = tableName + ":" + colName.toLowerCase() + ":" + genValue;
            uvhMap.put(key, pattern);
         }

         return uvhMap;
      }
   }

   public static void fillUVHValues(String xmlFilePath, DataObject updatedDO) throws DataAccessException {
      File xmlFile = new File(xmlFilePath);
      Long confFileId = getFileId(xmlFilePath);
      Map patternValues = getPatternValues(confFileId);
      DataObject existingXMLDO = null;
      DataObject diffDO = null;

      try {
         existingXMLDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(xmlFile.toURI().toURL().toExternalForm(), "UTF-8")), false, patternValues);
         diffDO = existingXMLDO.diff(updatedDO);
         updateUVHValues(diffDO, updatedDO, confFileId);
      } catch (Exception var8) {
         throw new DataAccessException("fillUVHValues: ", var8);
      }
   }

   private static void updateUVHValues(DataObject diffDO, DataObject updatedDO, Long confFileId) throws DataAccessException, MetaDataException {
      for (String tableName : (ArrayList)diffDO.getTableNames()) {
         Iterator<Row> dataIterator = diffDO.getRows(tableName);
         if (null != dataIterator && dataIterator.hasNext()) {
            ArrayList<String> uvhColumns = getUVHColumns(tableName);

            while (dataIterator.hasNext()) {
               Row curRow = dataIterator.next();

               for (String columnName : uvhColumns) {
                  Long genValue = (Long)curRow.get(columnName);
                  Row UVHValueRow = new Row("UVHValues");
                  UVHValueRow.set("FILEID", confFileId);
                  UVHValueRow.set("TABLE_NAME", tableName);
                  UVHValueRow.set("COLUMN_NAME", columnName);
                  UVHValueRow.set("PATTERN", tableName + ":" + columnName.toLowerCase(Locale.ENGLISH) + ":" + genValue);
                  UVHValueRow.set("GENVALUES", genValue);
                  updatedDO.addRow(UVHValueRow);
               }
            }
         }
      }
   }

   private static ArrayList<String> getUVHColumns(String tableName) throws MetaDataException {
      TableDefinition tDef = MetaDataUtil.getTableDefinitionByName(tableName);
      ArrayList<ColumnDefinition> colDefs = (ArrayList<ColumnDefinition>)tDef.getColumnList();
      ArrayList<String> uvhCols = new ArrayList<>();

      for (ColumnDefinition colDef : colDefs) {
         if (null != colDef.getUniqueValueGeneration() && colDef.getUniqueValueGeneration().getNameColumn() == null) {
            uvhCols.add(colDef.getColumnName());
         }
      }

      return uvhCols;
   }

   private static Long getFileId(String filePath) throws DataAccessException {
      String startPattern = "/conf/";
      int sIndex = filePath.indexOf(startPattern) + startPattern.length();
      String relativePath = filePath.substring(sIndex);
      SelectQuery query = new SelectQueryImpl(new Table("ConfFile"));
      Column urlCol = new Column("ConfFile", "URL");
      query.addSelectColumn(new Column("ConfFile", "FILEID"));
      query.addSelectColumn(urlCol);
      Criteria urlCriteria = new Criteria(urlCol, "*" + relativePath, 2);
      query.setCriteria(urlCriteria);
      DataObject rDo = DataAccess.get(query);
      Row fileIDRow = rDo.getFirstRow("ConfFile");
      return (Long)fileIDRow.get("FILEID");
   }

   private static HashMap getPatternValues(Long confFileId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(new Table("UVHValues"));
      HashMap patternVsValue = null;
      query.addSelectColumn(new Column("UVHValues", "*"));
      Criteria urlCriteria = new Criteria(new Column("UVHValues", "FILEID"), confFileId, 0);
      query.setCriteria(urlCriteria);
      DataObject sqlDO = DataAccess.get(query);
      if (sqlDO.size("UVHValues") > 0) {
         patternVsValue = new HashMap();
         Iterator keyiter = sqlDO.get("UVHValues", "PATTERN");
         Iterator valueiter = sqlDO.get("UVHValues", "GENVALUES");

         while (keyiter.hasNext()) {
            patternVsValue.put(keyiter.next(), valueiter.next());
         }
      }

      return patternVsValue;
   }

   public class DoXmlProps {
      private boolean carryOverGeneratedValues = false;
      private String root = "doxml";
      private String xmlVersion = "1.0";
      private String encodingString = Configuration.getString("do2xml.encoding", "iso-8859-1");
      private boolean handleEnDecryption = false;

      public void handleEnDecryption(boolean handleEnDecryption) {
         this.handleEnDecryption = handleEnDecryption;
      }

      public boolean isHandleEnDecryption() {
         return this.handleEnDecryption;
      }

      public void setCarryOverGeneratedValues(boolean condition) {
         this.carryOverGeneratedValues = condition;
      }

      public void setRoot(String root) {
         this.root = root;
      }

      public void setXmlVersion(String xmlVersion) {
         this.xmlVersion = xmlVersion;
      }

      public void setEncodingString(String encodingString) {
         this.encodingString = encodingString;
      }

      public boolean getCarryOverGeneratedValues() {
         return this.carryOverGeneratedValues;
      }

      public String getRoot() {
         return this.root;
      }

      public String getXmlVersion() {
         return this.xmlVersion;
      }

      public String getEncodingString() {
         return this.encodingString;
      }
   }
}
