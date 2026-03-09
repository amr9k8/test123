package com.manageengine.adssp.server.admin;

import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.framework.utils.crypto.EnDecryptUtil;
import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EncryptDBPassword extends EnDecryptUtil {
   private static Logger logger = Logger.getLogger(EncryptDBPassword.class.getName());
   private static String confFolderPath = ".." + File.separator + "conf" + File.separator;
   private static int algorithm = 2;
   private static String customerConfig = confFolderPath + "customer-config.xml";
   private static String newCustomConfig = confFolderPath + "new-customer-config.xml";
   private static String oldCustomConfig = confFolderPath + "old-customer-config.xml";
   private static String dataBaseParamsFilePath = confFolderPath + "database_params.conf";

   public static void main(String[] args) {
      try {
         String doEncryptDBPassword = "false";
         if (args.length <= 0) {
            System.exit(0);
         }

         doEncryptDBPassword = args[0];
         if (doEncryptDBPassword != null && doEncryptDBPassword.trim().equalsIgnoreCase("true")) {
            String reEncryptedDBPassword = CryptoUtil.getReEncryptedValue(
               readDBPassword(), algorithm, EnDecryptUtil.getCryptTag(), getNewCryptTag(newCustomConfig)
            );
            PersistenceUtil.updatePasswordInDBConf(reEncryptedDBPassword);
            renameCustomerConfig(newCustomConfig, false);
            logger.log(Level.INFO, "DB password is re-encrypted Successfully");
         } else if (doEncryptDBPassword != null && doEncryptDBPassword.trim().equalsIgnoreCase("revert")) {
            String reEncryptedDBPassword = CryptoUtil.getReEncryptedValue(
               readDBPassword(), algorithm, EnDecryptUtil.getCryptTag(), getNewCryptTag(oldCustomConfig)
            );
            PersistenceUtil.updatePasswordInDBConf(reEncryptedDBPassword);
            renameCustomerConfig(oldCustomConfig, true);
            logger.log(Level.INFO, "DB password is re-encrypted Successfully");
         }

         System.exit(0);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the ReEncryptDBPassword ::" + var3.getMessage());
         System.exit(-1);
      }
   }

   private static String readDBPassword() throws Exception {
      try (FileInputStream fileInputStream = new FileInputStream(dataBaseParamsFilePath)) {
         Properties properties = new Properties();
         properties.load(fileInputStream);
         return properties.getProperty("password");
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the getDBPassword ::" + var15.getMessage());
         throw new Exception("Unable to get the user password");
      }
   }

   private static String getNewCryptTag(String configFileName) throws Exception {
      try {
         File newCustomConfigFile = new File(configFileName);
         if (!newCustomConfigFile.exists()) {
            throw new ADSSPException("The new-customer-config.xml file is not found under the conf folder.");
         } else {
            ConfigurationParser parser = new ConfigurationParser(configFileName);
            return parser.getConfigurationValue("CryptTag");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the getNewCryptTag ::" + var3.getMessage());
         throw new Exception("Unable to get the getNewCryptTag");
      }
   }

   private static void renameCustomerConfig(String configFileName, boolean revert) throws Exception {
      try {
         File configFile = new File(customerConfig);
         File newConfigFile = new File(configFileName);
         if (!revert) {
            configFile.renameTo(new File(oldCustomConfig));
         } else {
            configFile.renameTo(new File(newCustomConfig));
         }

         newConfigFile.renameTo(new File(customerConfig));
         logger.log(Level.INFO, ":: config file is renamed successfully");
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in renameCustomConfig ::" + var4.getMessage());
         throw new Exception("Unable to process renameCustomConfig");
      }
   }
}
