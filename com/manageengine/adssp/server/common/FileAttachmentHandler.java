package com.manageengine.adssp.server.common;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class FileAttachmentHandler {
   private static Logger logger = Logger.getLogger(FileAttachmentHandler.class.getName());
   public static final String BASE_ATTACHMENT_DIRECTORY = FileUtil.WEBAPP_HOME + File.separator + "mail_attachments";
   public static final String BASE_TEMP_DIRECTORY = FileUtil.WEBAPP_HOME + File.separator + "temp" + File.separator + "mail_attachments";
   public static final String TEMP_MAIL_ATTACHMENT_PATH = "temp\\\\mail_attachments\\\\";
   public static final String IMAGE_LINKS = FileUtil.WEBAPP_HOME + File.separator + "image_links";
   public static final String SSP_EMAIL_ATTACHMENT_BUFFER = "SSPEmailAttachmentBufferTable";
   public static final String UNIQUE_ID = "UNIQUE_ID";
   public static final String CREATED_TIME = "CREATED_TIME";
   public static final String LOGIN_ID = "LOGIN_ID";
   public static final String MAIL_ATT_PATH = "MAIL_ATT_PATH";

   public static String storeFile(File formFile, String directory, String fileName) throws Exception {
      return FileUtil.storeFile(formFile, directory, fileName, FileUtil.WHITE_LISTED_FILE_PATHS.MAIL_ATTACHMENTS);
   }

   public static void removeUnusedMailAttachments(String baseFolder, JSONObject filesInUse) throws Exception {
      try {
         Iterator keys = filesInUse.keys();

         while (keys.hasNext()) {
            String folderName = (String)keys.next();
            List savedFiles = filesInUse.getJSONArray(folderName).toList();
            String serverHome = System.getProperty("user.dir");
            String directory = BASE_ATTACHMENT_DIRECTORY + File.separator + baseFolder;
            File file = new File(directory + File.separator + folderName);
            File[] fList = file.listFiles();
            if (fList != null) {
               for (int i = 0; i < fList.length; i++) {
                  String fileName = fList[i].getName();
                  if (!savedFiles.contains(fileName)) {
                     File removeFile = new File(file + File.separator + fList[i].getName());
                     if (FileUtil.isWritePermitted(removeFile.getCanonicalPath(), FileUtil.WHITE_LISTED_FILE_PATHS.MAIL_ATTACHMENTS)) {
                        removeFile.delete();
                     }

                     deleteFileInCluster(directory.replace(serverHome + File.separator + "..", "") + File.separator + folderName, removeFile.getName());
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in removeUnusedMailAttachments method ", (Throwable)var12);
      }
   }

   private static void deleteFileInCluster(String dirPath, String fileName) {
      try {
         if (!ClusterUtil.isClusteringEnabledAndActive()) {
            return;
         }

         HashMap<String, Object> data = new HashMap<>();
         List<String> filePaths = new ArrayList<>();
         filePaths.add(dirPath + File.separator + fileName);
         data.put("OPERATION", "DELETE_FILES");
         data.put("FILES", filePaths);
         ClusterManager.getInstance().sendMessage(data, (List)null, -1L);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in deleteFileInCluster method ", (Throwable)var4);
      }
   }

   public static void deleteMailAttachmentFolder(String baseFolder, ArrayList<String> savedFolders) {
      try {
         String resource = BASE_ATTACHMENT_DIRECTORY + baseFolder + "\\\\";
         Collection<String> tmFiles = new ArrayList<>();
         if (!resource.equals("-")) {
            File cpFile = new File(resource);
            File[] fList = cpFile.listFiles();
            if (fList != null) {
               for (int k = 0; k < fList.length; k++) {
                  String attachName = fList[k].getName();
                  tmFiles.add(attachName);
               }
            }
         }

         ArrayList<String> destinationList = new ArrayList<>(tmFiles);
         destinationList.removeAll(savedFolders);
         File file = new File(resource);
         File[] fList = file.listFiles();
         if (fList != null) {
            for (int i = 0; i < destinationList.size(); i++) {
               for (int j = 0; j < fList.length; j++) {
                  if (fList[j].getName().contains(destinationList.get(i))) {
                     String[] entries = fList[j].list();

                     for (String s : entries) {
                        File currentFile = new File(fList[j].getPath(), s);
                        if (FileUtil.isWritePermitted(currentFile.getCanonicalPath(), FileUtil.WHITE_LISTED_FILE_PATHS.MAIL_ATTACHMENTS)) {
                           currentFile.delete();
                        }

                        deleteFileInCluster(resource.replace(System.getProperty("server.dir"), "") + fList[j].getName(), currentFile.getName());
                     }

                     fList[j].delete();
                     deleteFileInCluster(resource.replace(System.getProperty("server.dir"), "") + fList[j].getName(), "");
                     break;
                  }
               }
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in deleteMailAttachmentFolder method ", (Throwable)var15);
      }
   }

   public static void deleteBufferEntries(ArrayList uniqueIds, Long loginId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPEmailAttachmentBufferTable", "LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPEmailAttachmentBufferTable", "UNIQUE_ID"), uniqueIds.toArray(), 8));
         DBUtil.getPersistence().delete(crit);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in deleteBufferEntries method ", (Throwable)var3);
      }
   }

   public static void cleanUpBufferTableEntries() {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPEmailAttachmentBufferTable");
         DBUtil.getPersistence().delete(deleteQuery);
         deleteTempMailAttFolder();
         deleteMailAttachmentFolder("scheduler", SoonToExpireHandler.getSavedFolders());
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in cleanUpBufferTableEntries method ", (Throwable)var1);
      }
   }

   public static void deleteTempMailAttFolder() {
      try {
         FileUtils.deleteDirectory(new File(BASE_TEMP_DIRECTORY));
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in deleteTempMailAttFolder method ", (Throwable)var1);
      }
   }

   public static void cleanUpBufferAttachmentDetails() {
      long oneDayBeforeDuration = System.currentTimeMillis() - 86400000L;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPEmailAttachmentBufferTable", "CREATED_TIME"), oneDayBeforeDuration, 6);
         DataObject obj = DBUtil.getPersistence().get("SSPEmailAttachmentBufferTable", crit);
         if (!obj.isEmpty()) {
            Iterator rows = obj.getRows("SSPEmailAttachmentBufferTable");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               String folderName = row.get("MAIL_ATT_PATH").toString().replace("mail_attachments\\\\", "");
               FileUtils.deleteDirectory(new File(BASE_TEMP_DIRECTORY + File.separator + folderName));
            }
         }

         DBUtil.getPersistence().delete(crit);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in cleanUpBufferEntries method " + var7);
      }
   }

   public static void deleteUnUsedFolders(String baseFolder, ArrayList<String> unUsedFolders) {
      try {
         String directory = BASE_ATTACHMENT_DIRECTORY + File.separator + baseFolder;

         for (String folderName : unUsedFolders) {
            FileUtils.deleteDirectory(new File(directory + File.separator + folderName));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in deleteUnUsedFolders method " + var5);
      }
   }

   public static String getBufferTableData(String uniqueId, Long loginId) {
      String mailAttPath = null;

      try {
         if (!StringUtil.isEmpty(uniqueId) && !uniqueId.equals("-")) {
            Criteria crit = new Criteria(Column.getColumn("SSPEmailAttachmentBufferTable", "UNIQUE_ID"), uniqueId, 0);
            DataObject obj = DBUtil.getPersistence().get("SSPEmailAttachmentBufferTable", crit);
            if (!obj.isEmpty()) {
               Row row = obj.getFirstRow("SSPEmailAttachmentBufferTable");
               if (loginId.equals(row.get("LOGIN_ID"))) {
                  mailAttPath = row.get("MAIL_ATT_PATH").toString().replace("mail_attachments\\\\", "");
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getBufferTableData method ", (Throwable)var6);
      }

      return mailAttPath;
   }

   public static Long createMailAttachmentIdentifier(Long loginId, String folderName) {
      Long uniqueId = 0L;

      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         String mailPath = "mail_attachments\\\\" + folderName;
         Row r = new Row("SSPEmailAttachmentBufferTable");
         r.set("LOGIN_ID", loginId);
         r.set("CREATED_TIME", folderName);
         r.set("MAIL_ATT_PATH", mailPath);
         dataObject.addRow(r);
         DBUtil.getPersistence().add(dataObject);
         uniqueId = (Long)r.get("UNIQUE_ID");
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in createMailAttachmentIdentifier method ", (Throwable)var6);
      }

      return uniqueId;
   }

   public static void moveTempFileToMailAttachDirectory(String baseFolder, String destinationFolder) {
      String baseDirectory = FileUtil.WEBAPP_HOME + File.separator + baseFolder;
      String destinationDirectory = FileUtil.WEBAPP_HOME + File.separator + destinationFolder;

      try {
         File file = new File(baseDirectory);
         File[] fList = file.listFiles();
         if (fList != null) {
            for (int i = 0; i < fList.length; i++) {
               String fName = fList[i].getName();
               File tempFiles = new File(file + File.separator + fName);
               FileUtil.storeFile(tempFiles, destinationDirectory, fName, FileUtil.WHITE_LISTED_FILE_PATHS.MAIL_ATTACHMENTS);
            }
         }

         FileUtil.deleteDirectory(baseDirectory);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in moveTempFileToMailAttachDirectory method ", (Throwable)var9);
      }
   }
}
