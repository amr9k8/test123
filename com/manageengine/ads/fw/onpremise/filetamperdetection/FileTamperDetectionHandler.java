package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.GroupByColumn;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.File;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class FileTamperDetectionHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String baseDirectory = System.getProperty("server.home");

   protected static void updateTamperedAuditTable(JSONArray files, boolean isTamperedFile) {
      try {
         for (int i = 0; i < files.length(); i++) {
            JSONObject fileDetails = files.getJSONObject(i);
            JSONObject rowDataAsJSON = new JSONObject();
            rowDataAsJSON.put("FILE_NAME", fileDetails.optString("FILE_NAME", null));
            rowDataAsJSON.put("FILE_PATH", fileDetails.optString("FILE_PATH", null));
            rowDataAsJSON.put("FILE_SIZE", fileDetails.optString("FILE_SIZE", null));
            rowDataAsJSON.put("IS_TAMPERED", isTamperedFile);
            if (isTamperedFile) {
               rowDataAsJSON.put("TAMPERED_CHECKSUM", fileDetails.optString("CURRENT_CHECKSUM", null));
               rowDataAsJSON.put("EXPECTED_CHECKSUM", fileDetails.optString("EXPECTED_CHECKSUM", null));
               rowDataAsJSON.put("IS_CUSTOM_FILE", fileDetails.optBoolean("IS_CUSTOM_FILE"));
            } else {
               rowDataAsJSON.put("IS_CUSTOM_FILE", true);
            }

            if (FileTamperDetectionUtil.getLastScannedMillis() != 0L) {
               rowDataAsJSON.put("SCANNED_TIME", FileTamperDetectionUtil.getLastScannedMillis());
            }

            DBUtil.addRow("FwFileTamperDetectionAudit", rowDataAsJSON);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in updating audit values into DB", (Throwable)var5);
      }
   }

   protected static JSONObject getFileTamperDetectionParams() {
      JSONObject params = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionParams", criteria);
         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               params.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return params;
   }

   protected static void setFileTamperDetectionParams(String paramName, String paramValue) {
      try {
         JSONObject rowDataAsJSON = new JSONObject();
         rowDataAsJSON.put("PARAM_VALUE", paramValue);
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionParams", "PARAM_NAME"), paramName, 0);
         DBUtil.updateRow("FwFileTamperDetectionParams", criteria, rowDataAsJSON);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   protected static Map<String, String> getWhitelistedFilesMap() throws Exception {
      Map<String, String> whitelistedFiles = new HashMap<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_SCAN_ENABLED"), true, 0);
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionWhitelistedFiles", criteria);
         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               whitelistedFiles.put(
                  new File(row.get("FILE_PATH").toString() + File.separator + row.get("FILE_NAME").toString()).toString(), row.get("CHECKSUM").toString()
               );
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getWhitelistedFilesMap()", (Throwable)var4);
      }

      return whitelistedFiles;
   }

   protected static Map<String, Long> getWhitelistedFileIdMap() throws Exception {
      return getWhitelistedFileIdMap(false);
   }

   protected static Map<String, Long> getWhitelistedFileIdMap(boolean isStandalonePersistence) throws Exception {
      Map<String, Long> whitelistedFileId = new HashMap<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_SCAN_ENABLED"), true, 0);
         Iterator rows = null;
         if (isStandalonePersistence) {
            DataObject dataObj = CommonUtil.getPersistence().get("FwFileTamperDetectionWhitelistedFiles", criteria);
            rows = dataObj.getRows("FwFileTamperDetectionWhitelistedFiles");
         } else {
            rows = DBUtil.getRows("FwFileTamperDetectionWhitelistedFiles", criteria);
         }

         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               whitelistedFileId.put(
                  new File(row.get("FILE_PATH").toString() + File.separator + row.get("FILE_NAME").toString()).toString(), (Long)row.get("FILE_ID")
               );
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getWhitelistedFileIdMap()", (Throwable)var5);
      }

      return whitelistedFileId;
   }

   protected static JSONArray getNewFiles() throws Exception {
      JSONArray newFiles = new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_CUSTOM_FILE"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_SCAN_ENABLED"), false, 0));
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionWhitelistedFiles", criteria);
         int i = 0;
         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject newFile = new JSONObject();
               newFile.put("FILE_ID", (Long)row.get("FILE_ID"));
               newFile.put("FILE_NAME", row.get("FILE_NAME").toString());
               newFile.put("FILE_PATH", new File(baseDirectory).getCanonicalPath() + row.get("FILE_PATH").toString());
               newFile.put("FILE_SIZE", row.get("FILE_SIZE").toString());
               newFile.put("FILE_TYPE", getFileExtension(row.get("FILE_NAME").toString()));
               newFiles.put(i, newFile);
               i++;
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in getNewFiles()", (Throwable)var6);
      }

      return newFiles;
   }

   protected static JSONArray getTamperedFiles() throws Exception {
      JSONArray tamperedFiles = new JSONArray();

      try {
         Criteria monitorCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionMonitoredFiles", "IS_TAMPERED"), true, 0);
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionMonitoredFiles", monitorCriteria);
         int i = 0;
         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject tamperedFileDetails = new JSONObject();
               Criteria whitelistCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "FILE_ID"), (Long)row.get("FILE_ID"), 0);
               Row whitelistRow = DBUtil.getFirstRow("FwFileTamperDetectionWhitelistedFiles", whitelistCriteria);
               if (whitelistRow != null) {
                  tamperedFileDetails.put("FILE_NAME", whitelistRow.get("FILE_NAME").toString());
                  tamperedFileDetails.put("FILE_PATH", new File(baseDirectory).getCanonicalPath() + whitelistRow.get("FILE_PATH").toString());
                  tamperedFileDetails.put("FILE_TYPE", getFileExtension(whitelistRow.get("FILE_NAME").toString()));
                  tamperedFileDetails.put("EXPECTED_CHECKSUM", whitelistRow.get("CHECKSUM").toString());
                  tamperedFileDetails.put("IS_CUSTOM_FILE", (Boolean)whitelistRow.get("IS_CUSTOM_FILE"));
               }

               tamperedFileDetails.put("FILE_SIZE", row.get("CURRENT_FILE_SIZE").toString());
               ADSResourceBundle rb = I18N.getInstance().getBundle();
               String currentChecksum = (String)row.get("CURRENT_CHECKSUM");
               if (currentChecksum != null) {
                  tamperedFileDetails.put("CURRENT_CHECKSUM", currentChecksum);
               } else {
                  tamperedFileDetails.put("CURRENT_CHECKSUM", rb.getString("ads.admin.product_settings.file_tamper_detection.info.checksum.access_block"));
               }

               tamperedFiles.put(i, tamperedFileDetails);
               i++;
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in getTamperedFiles()", (Throwable)var10);
      }

      return tamperedFiles;
   }

   protected static JSONArray getMonitoredFiles() throws Exception {
      JSONArray monitoredFiles = new JSONArray();

      try {
         Criteria monitorCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionMonitoredFiles", "IS_TAMPERED"), false, 0);
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionMonitoredFiles", monitorCriteria);
         int i = 0;
         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject monitoredFileDetails = new JSONObject();
               Criteria whitelistCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "FILE_ID"), (Long)row.get("FILE_ID"), 0);
               Row whitelistRow = DBUtil.getFirstRow("FwFileTamperDetectionWhitelistedFiles", whitelistCriteria);
               if (whitelistRow != null) {
                  monitoredFileDetails.put("FILE_NAME", whitelistRow.get("FILE_NAME").toString());
                  monitoredFileDetails.put("FILE_PATH", new File(baseDirectory).getCanonicalPath() + whitelistRow.get("FILE_PATH").toString());
                  monitoredFileDetails.put("FILE_SIZE", whitelistRow.get("FILE_SIZE").toString());
                  monitoredFileDetails.put("FILE_TYPE", getFileExtension(whitelistRow.get("FILE_NAME").toString()));
               }

               monitoredFiles.put(i, monitoredFileDetails);
               i++;
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in getMonitoredFiles()", (Throwable)var8);
      }

      return monitoredFiles;
   }

   protected static JSONArray getSecondaryWhitelistedFiles() throws Exception {
      JSONArray secondaryWhitelistedFiles = new JSONArray();

      try {
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionSecondaryWhitelistedFiles", (Criteria)null);
         int i = 0;
         if (rows != null) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject rowDetails = new JSONObject();
               rowDetails.put("FILE_ID", (Long)row.get("FILE_ID"));
               rowDetails.put("CHECKSUM", row.get("CHECKSUM").toString());
               secondaryWhitelistedFiles.put(i, rowDetails);
               i++;
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getSecondaryWhitelistedFiles()", (Throwable)var5);
      }

      return secondaryWhitelistedFiles;
   }

   public static void addDefaultWhitelistedFile(String homeDir, String filePath, String fileName) throws Exception {
      try {
         String fullFileName = filePath + File.separator + fileName;
         File inputFile = new File(homeDir + fullFileName);
         if (inputFile.exists()) {
            JSONObject rowDataAsJSON = new JSONObject();
            rowDataAsJSON.put("FILE_NAME", fileName);
            rowDataAsJSON.put("FILE_PATH", filePath);
            rowDataAsJSON.put("FILE_SIZE", FileTamperDetectionUtil.getFileSize(homeDir, fullFileName));
            rowDataAsJSON.put("CHECKSUM", FileTamperDetectionUtil.getFileChecksum(homeDir, fullFileName));
            rowDataAsJSON.put("IS_CUSTOM_FILE", true);
            DBUtil.addRow("FwFileTamperDetectionWhitelistedFiles", rowDataAsJSON);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in addDefaultWhitelistedFile()", (Throwable)var6);
      }
   }

   public static void updateExcludeDirectory(boolean isAddDirectoryPattern, String dir) throws Exception {
      try {
         String existingExcludeDir = null;
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         criteria = criteria.and(new Criteria(Column.getColumn("FwFileTamperDetectionParams", "PARAM_NAME"), "EXCLUDE_DIRECTORY_PATTERN", 0));
         DataObject dO = CommonUtil.getPersistence().get("FwFileTamperDetectionParams", criteria);
         if (!dO.isEmpty()) {
            existingExcludeDir = (String)dO.getRow("FwFileTamperDetectionParams").get("PARAM_VALUE");
         }

         if (isAddDirectoryPattern) {
            if (existingExcludeDir != null) {
               setFileTamperDetectionParams("EXCLUDE_DIRECTORY_PATTERN", existingExcludeDir + "|" + dir);
            } else {
               setFileTamperDetectionParams("EXCLUDE_DIRECTORY_PATTERN", dir);
            }
         } else if (existingExcludeDir != null && !existingExcludeDir.isEmpty()) {
            if (existingExcludeDir.contains("|")) {
               String[] excludeDir = existingExcludeDir.split("\\|");
               StringBuilder newExcludeDirPattern = new StringBuilder();

               for (int i = 0; i < excludeDir.length; i++) {
                  if (!excludeDir[i].equalsIgnoreCase(dir)) {
                     if (i != 0) {
                        newExcludeDirPattern.append("|");
                     }

                     newExcludeDirPattern.append(excludeDir[i]);
                  }
               }

               setFileTamperDetectionParams("EXCLUDE_DIRECTORY_PATTERN", newExcludeDirPattern.toString());
            } else if (existingExcludeDir.equalsIgnoreCase(dir)) {
               setFileTamperDetectionParams("EXCLUDE_DIRECTORY_PATTERN", "");
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in updateExcludeDirectory()", (Throwable)var8);
      }
   }

   protected static String getWhitelistExtensions() throws Exception {
      String whitelistExtensions = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         criteria = criteria.and(new Criteria(Column.getColumn("FwFileTamperDetectionParams", "PARAM_NAME"), "WHITELIST_EXTENSION_PATTERN", 0));
         DataObject dO = CommonUtil.getPersistence().get("FwFileTamperDetectionParams", criteria);
         if (!dO.isEmpty()) {
            whitelistExtensions = (String)dO.getRow("FwFileTamperDetectionParams").get("PARAM_VALUE");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in getWhitelistExtensions()", (Throwable)var3);
      }

      return whitelistExtensions;
   }

   protected static JSONArray getNotifyUserDetails() {
      JSONArray notifyUserList = new JSONArray();

      try {
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionNotifyUsers", (Criteria)null);
         if (rows != null) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject notifyUserDetails = new JSONObject();
               notifyUserDetails.put("DISPLAY_NAME", rb.getString((String)row.get("CLIENT_VALUE")));
               notifyUserDetails.put("SERVER_VALUE", row.get("SERVER_VALUE"));
               notifyUserDetails.put("ID", String.valueOf((Long)row.get("ID")));
               notifyUserDetails.put("IS_ENABLED", (Boolean)row.get("IS_ENABLED"));
               notifyUserList.put(notifyUserDetails);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return notifyUserList;
   }

   protected static void setNotifyUserDetails(String userList) {
      try {
         DBUtil.updateRows("FwFileTamperDetectionNotifyUsers", (Criteria)null, "IS_ENABLED", "false");
         String[] notifyUserList = userList.split(",");

         for (int j = 0; j < notifyUserList.length; j++) {
            JSONObject rowDataAsJSON = new JSONObject();
            Criteria c = new Criteria(Column.getColumn("FwFileTamperDetectionNotifyUsers", "SERVER_VALUE"), notifyUserList[j], 0);
            rowDataAsJSON.put("IS_ENABLED", true);
            DBUtil.updateRow("FwFileTamperDetectionNotifyUsers", c, rowDataAsJSON);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   protected static void postCustomFileAction() {
      try {
         Criteria customCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_CUSTOM_FILE"), true, 0);
         customCriteria = customCriteria.and(new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_SCAN_ENABLED"), true, 0));
         Iterator rows = DBUtil.getRows("FwFileTamperDetectionWhitelistedFiles", customCriteria);
         if (rows != null) {
            while (rows.hasNext()) {
               Row customRow = (Row)rows.next();
               String fileName = customRow.get("FILE_NAME").toString();
               String filePath = customRow.get("FILE_PATH").toString();
               File file = new File(baseDirectory + File.separator + filePath + File.separator + fileName);
               if (!file.exists()) {
                  Criteria removeCriteria = new Criteria(
                     Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "FILE_ID"), (Long)customRow.get("FILE_ID"), 0
                  );
                  clearTableData(removeCriteria);
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }
   }

   protected static void clearTableData(Criteria criteria) {
      try {
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.INFO, var2.getMessage());
      }
   }

   protected static void clearTableData(DeleteQuery deleteQuery) {
      try {
         CommonUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   private static String getFileExtension(String fileName) {
      String extension = null;

      try {
         int extIndex = fileName.lastIndexOf(46);
         extension = fileName.substring(extIndex);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return extension;
   }

   public static String getMETrackAudit() {
      JSONObject auditDetails = new JSONObject();

      try {
         boolean isFeatureEnabled = FeatureUtil.isFeatureEnabled("PRODUCT_FILE_TAMPER_DETECTION");
         auditDetails.put("IS_FILE_TAMPER_DETECTION_ENABLED", isFeatureEnabled);
         if (isFeatureEnabled) {
            JSONArray newFileList = getAuditDetails(false);
            if (newFileList != null) {
               auditDetails.put("NEW_FILE_COUNT", newFileList.length());
            }

            JSONArray tamperFileList = getAuditDetails(true);
            if (tamperFileList != null) {
               int tamperFileCount = tamperFileList.length();
               auditDetails.put("TAMPERED_FILE_COUNT", tamperFileCount);
               if (tamperFileCount > 0) {
                  int fileDetailsLength = FileTamperDetectionUtil.getFileTamperDetectionParamValue().optInt("METRACK_TAMPERED_FILE_DETAILS_LENGTH", 5);
                  if (tamperFileCount <= fileDetailsLength) {
                     auditDetails.put("FILE_DETAILS", tamperFileList);
                  } else {
                     JSONArray trimmedTamperFileList = new JSONArray();

                     for (int i = 0; i < fileDetailsLength; i++) {
                        trimmedTamperFileList.put(tamperFileList.getJSONObject(i));
                     }

                     auditDetails.put("FILE_DETAILS", trimmedTamperFileList);
                  }
               }
            }

            auditDetails.put("LAST_SCANNED_TIME", FileTamperDetectionUtil.getLastScannedMillis());
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return auditDetails.toString();
   }

   private static JSONArray getAuditDetails(boolean isTampered) {
      JSONArray fileList = new JSONArray();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwFileTamperDetectionAudit"));
         Column col1 = new Column("FwFileTamperDetectionAudit", "FILE_NAME");
         Column col2 = new Column("FwFileTamperDetectionAudit", "FILE_PATH");
         Column col3 = new Column("FwFileTamperDetectionAudit", "SCANNED_TIME");
         ArrayList colList = new ArrayList();
         colList.add(col1);
         colList.add(col2);
         Column latestScanTime = col3.maximum();
         latestScanTime.setColumnAlias("LATEST_SCAN_TIME");
         colList.add(latestScanTime);
         query.addSelectColumns(colList);
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionAudit", "IS_TAMPERED"), isTampered, 0);
         query.setCriteria(criteria);
         List<GroupByColumn> groupColList = new ArrayList<>();
         GroupByColumn fileNameColumn = new GroupByColumn(new Column("FwFileTamperDetectionAudit", "FILE_NAME"), true);
         GroupByColumn filePathColumn = new GroupByColumn(new Column("FwFileTamperDetectionAudit", "FILE_PATH"), true);
         groupColList.add(fileNameColumn);
         groupColList.add(filePathColumn);
         GroupByClause columnGroup = new GroupByClause(groupColList);
         query.setGroupByClause(columnGroup);
         SortColumn sortColumn = new SortColumn(latestScanTime, false);
         query.addSortColumn(sortColumn);
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject fileDetails = new JSONObject();
            fileDetails.put("FILE_NAME", (String)dataSet.getValue("FILE_NAME"));
            String filePath = (String)dataSet.getValue("FILE_PATH");
            fileDetails.put("FILE_PATH", new File(filePath.substring(new File(baseDirectory).getCanonicalPath().length())).toString());
            fileDetails.put("IS_TAMPERED", isTampered);
            fileList.put(fileDetails);
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, " ", (Throwable)var22);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return fileList;
   }
}
