package com.manageengine.ads.fw.migration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.security.AES256BlockCipher;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import com.zoho.net.handshake.HandShakeUtil;
import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FilenameFilter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.spec.AlgorithmParameterSpec;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.swing.JOptionPane;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class CryptAlgoMigration extends StandAlonePersistence {
   private static Logger logger = Logger.getLogger(CryptAlgoMigration.class.getName());
   private static boolean dbSyncMigration = true;
   private static String[] arguments;
   static String supportMailId;
   static String alertMsgTitle;
   static ADSResourceBundle rb;
   static boolean consoleMode;
   public static String alertMsg;

   public void runStandAlone(String... args) {
      arguments = args;
      if (StartupUtil.isFirstTimeStartup()) {
         alertMsg = MessageFormat.format(rb.getString("ads.system.crypto_migration.alert_start_product"), supportMailId);
         if (!consoleMode) {
            JOptionPane.showMessageDialog(null, alertMsg, alertMsgTitle, -1);
         } else {
            ConsoleOut.println("\n********" + alertMsg + "********\n");
         }
      } else {
         super.runStandAlone(args);
      }
   }

   public void postPopulation() throws Exception {
      if (HandShakeUtil.isServerListening()) {
         alertMsg = MessageFormat.format(rb.getString("ads.system.crypto_migration.alert_server_running"), CommonUtil.getProductDisplayName());
         if (!consoleMode) {
            JOptionPane.showMessageDialog(null, alertMsg, alertMsgTitle, -1);
            return;
         }

         ConsoleOut.println("\n********" + alertMsg + "********\n");
      }

      if (arguments != null && arguments.length > 0 && arguments[0].equals("false")) {
         dbSyncMigration = false;
         logger.log(Level.INFO, "DbSync Migration Skipped........");
      }

      try {
         LoggerUtil.initLog("cryptAlgoMigration", false);
         regenerateADSSecretKeys();
      } catch (Exception var2) {
         alertMsg = MessageFormat.format(rb.getString("ads.system.crypto_migration.alert_failure"), supportMailId);
         logger.log(Level.INFO, "Exception while regenerate secret keys", (Throwable)var2);
      }

      if (!consoleMode) {
         JOptionPane.showMessageDialog(null, alertMsg, alertMsgTitle, -1);
      } else {
         ConsoleOut.println("\n********" + alertMsg + "********\n");
      }
   }

   private static void regenerateADSSecretKeys() throws Exception {
      try {
         int ADS_SECRETS_BLOCK_SIZE = 32;
         logger.log(Level.INFO, "Started generating random ADS secret keys");
         String tableName = "ADSSecretKeys";
         String[] keyNames = new String[]{"ADS_ENCRYPT_DECRYPT", "DBSYNC_ENCRYPT_DECRYPT"};
         Criteria criteria = new Criteria(Column.getColumn(tableName, "SECRET_KEY"), keyNames, 8);
         DataObject dataObject = DataAccess.get(tableName, criteria);
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows(tableName);

            while (rowsIterator.hasNext()) {
               Row secretKeyRow = (Row)rowsIterator.next();
               String columnName = (String)secretKeyRow.get("SECRET_KEY");
               String oldKey = (String)secretKeyRow.get("SECRET_VALUE");
               String newKey = StringUtil.generateRandomString(ADS_SECRETS_BLOCK_SIZE);
               JSONObject columns = DBUtil.getRowAsJSON(secretKeyRow);
               columns.remove("SECRET_ID");
               columns.put("LAST_UPDATE_TIME", System.currentTimeMillis());
               DBUtil.addRow("ADSSecretKeysHistory", columns);
               if (columnName.equals("ADS_ENCRYPT_DECRYPT")) {
                  dataObject.merge(migrateEncryptedValues(oldKey, newKey));
               }

               if (columnName.equals("DBSYNC_ENCRYPT_DECRYPT") && dbSyncMigration) {
                  migrateDBSyncEncrptedValues(oldKey, newKey);
               }

               secretKeyRow.set("SECRET_VALUE", newKey);
               dataObject.updateRow(secretKeyRow);
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in  regenerateADSSecretKeys " + var11.getMessage(), (Throwable)var11);
         throw var11;
      }
   }

   private static void migrateDBSyncEncrptedValues(String oldKey, String newKey) throws Exception {
      logger.log(Level.INFO, "DBSYNC_ENCRYPT_DECRYPT Migration Started....... ");
      String dataFolder = getDBSyncLogFolder();
      File folder = new File(dataFolder);
      if (folder.exists() && folder.isDirectory()) {
         File[] datFiles = folder.listFiles(new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
               return name.endsWith(".dat");
            }
         });
         int totalFileCount = datFiles.length;
         int migratedSuccessCount = 0;

         for (File file : datFiles) {
            if (file.isFile()) {
               List<String> encryptedList = new ArrayList<>();
               logger.log(Level.INFO, "Going to re-encrypt - " + file.getName());

               String line;
               try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                  while ((line = reader.readLine()) != null) {
                     String decryptValue = decrypt(line, oldKey);
                     String encryptValue = encrypt(decryptValue, newKey);
                     encryptedList.add(encryptValue);
                  }
               } catch (Exception var27) {
                  logger.log(Level.INFO, "Re-encrytion failed for :" + file.getName(), (Throwable)var27);
                  continue;
               }

               Files.write(
                  Paths.get(file.getCanonicalPath()), encryptedList, StandardCharsets.UTF_8, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING
               );
               migratedSuccessCount++;
            }
         }

         int failedCount = totalFileCount - migratedSuccessCount;
         if (failedCount > 0) {
            alertMsg = MessageFormat.format(rb.getString("ads.system.crypto_migration.alert_failure"), supportMailId);
         }

         logger.log(Level.INFO, " Migration status - Success : " + migratedSuccessCount + " , Failed : " + (totalFileCount - migratedSuccessCount));
         logger.log(Level.INFO, "DBSYNC_ENCRYPT_DECRYPT Migration completed.............");
      }
   }

   private static DataObject migrateEncryptedValues(String oldKey, String newKey) throws Exception {
      logger.log(Level.INFO, "ADS_ENCRYPT_DECRYPT Migration Started.............");
      Criteria c = new Criteria(Column.getColumn("ADSProductParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0, false);
      c = c.and(new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "KEYSTORE_PASS", 0));
      DataObject obj = CommonUtil.getPersistence().get("ADSProductParams", c);
      if (!obj.isEmpty()) {
         Row row = obj.getFirstRow("ADSProductParams");
         String encryptedPass = (String)row.get("PARAM_VALUE");
         if (encryptedPass != null && !encryptedPass.isEmpty()) {
            String keyStorePass = decrypt(encryptedPass, oldKey);
            String newValue = encrypt(keyStorePass, newKey);
            row.set("PARAM_VALUE", newValue);
            obj.updateRow(row);
            logger.log(Level.INFO, "Successfully re-encrypted  KEYSTORE_PASS value");
         }
      } else {
         logger.log(Level.INFO, "Skipped KEYSTORE_PASS re-encryption");
      }

      SelectQuery sq = new SelectQueryImpl(new Table("ADSTFAProviderModes"));
      sq.addJoin(new Join("ADSTFAProviderModes", "ADSTFAModeParams", new String[]{"MODE_ID"}, new String[]{"MODE_ID"}, 2));
      sq.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
      sq.addSelectColumn(Column.getColumn("ADSTFAModeParams", "*"));
      Criteria criteria = new Criteria(
         Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), new String[]{"TFA_RADIUS_AUTHENTICATOR", "TFA_DUO_AUTHENTICATOR"}, 8
      );
      criteria = criteria.and(new Criteria(Column.getColumn("ADSTFAModeParams", "PARAM_NAME"), new String[]{"S_KEY", "SERVER_SECRET"}, 8));
      sq.setCriteria(criteria);
      DataObject tfaObj = CommonUtil.getPersistence().get(sq);
      if (!tfaObj.isEmpty()) {
         Iterator iterator = tfaObj.getRows("ADSTFAModeParams");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String encryptedValue = (String)row.get("PARAM_VALUE");
            if (encryptedValue != null && !encryptedValue.isEmpty()) {
               String decryptedValue = decrypt(encryptedValue, oldKey);
               String newEncryptedValue = encrypt(decryptedValue, newKey);
               row.set("PARAM_VALUE", newEncryptedValue);
               tfaObj.updateRow(row);
               logger.log(Level.INFO, "Successfully re-encrypted " + row.get("PARAM_NAME") + " value");
            } else {
               logger.log(Level.INFO, "Due to empty value re-encryption skipped for " + row.get("PARAM_NAME"));
            }
         }
      }

      logger.log(Level.INFO, "ADS_ENCRYPT_DECRYPT Migration completed.............");
      obj.merge(tfaObj);
      return obj;
   }

   private static String encrypt(String plainText, String salt) throws Exception {
      AES256BlockCipher aes256BlockCipher = new AES256BlockCipher();
      return aes256BlockCipher.encrypt(plainText, salt);
   }

   public static String decrypt(String cipherText, String salt) throws Exception {
      try {
         AES256BlockCipher aes256BlockCipher = new AES256BlockCipher();
         return aes256BlockCipher.decrypt(cipherText, salt);
      } catch (Exception var8) {
         if (salt.length() == 16) {
            logger.log(Level.INFO, "Try using old decrypt method");
            Cipher decryptionCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            SecretKeySpec secretKey = new SecretKeySpec(salt.getBytes(), "AES");
            AlgorithmParameterSpec paramSpec = new IvParameterSpec(salt.getBytes());
            decryptionCipher.init(2, secretKey, paramSpec);
            byte[] decodedData = Base64.decodeBase64(cipherText.getBytes());
            byte[] decryptedData = decryptionCipher.doFinal(decodedData);
            return new String(decryptedData);
         } else {
            throw var8;
         }
      }
   }

   private static String getDBSyncLogFolder() {
      String tableName = "ADSDBSynchronization";
      String columnName = "LOG_FILE_PATH";
      String dbSyncLogFolderName = System.getProperty("server.home") + File.separator + "data";

      try {
         DataObject dataObject = DataAccess.get(tableName, (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow(tableName);
            dbSyncLogFolderName = (String)r.get(columnName);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while getting Dbsync log folder name", (Throwable)var5);
      }

      return dbSyncLogFolderName;
   }

   static {
      try {
         rb = I18N.getSystemInstance().getSystemBundle();
         consoleMode = GraphicsEnvironment.isHeadless();
         supportMailId = rb.getString("ads.common.text.email");
         alertMsgTitle = MessageFormat.format(rb.getString("ads.system.crypto_migration.alert_title"), CommonUtil.getProductName());
         alertMsg = rb.getString("ads.system.crypto_migration.alert_success");
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception while getting property values ", (Throwable)var1);
      }
   }
}
