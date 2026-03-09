package com.adventnet.sym.adsm.start;

import com.adventnet.mfw.ChangeECTag;
import com.adventnet.persistence.ConfigurationParser;
import java.io.File;
import java.io.FileOutputStream;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Properties;
import java.util.Scanner;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ECTagGenerator {
   private static final String ALPHA_NUMERIC_STRING = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
   private static final int ECTAG_LENGTH = 16;
   private static final int MSSQL_MASTER_KEY_LENGTH = 22;
   private static final Logger LOGGER = Logger.getLogger(ECTagGenerator.class.getName());

   public static void main(String[] args) {
      FileOutputStream fos = null;

      try {
         String defaultPath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";
         String ecTagPropPath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "ectag.properties";
         if (args.length != 0) {
            Scanner sc = new Scanner(System.in);
            System.out.print("Are you sure you want to change the encryption key (y/n) ? : ");
            String userInput = sc.nextLine().trim();
            if (!userInput.equalsIgnoreCase("y") && !userInput.equalsIgnoreCase("yes")) {
               System.out.println("Exit the operation...");
            } else {
               ConfigurationParser currentFileParser = new ConfigurationParser(defaultPath);
               HashMap<String, String> currentConfNameVsValue = currentFileParser.getConfigurationValues();
               fos = new FileOutputStream(ecTagPropPath, true);
               Properties prop = new Properties();
               prop.setProperty(String.valueOf(System.currentTimeMillis()), currentConfNameVsValue.get("ECTag"));
               prop.store(fos, null);
               ChangeECTag.main(new String[]{generateECTag()});
            }
         } else if (new File(defaultPath).exists()) {
            System.out.println("customer-config.xml already exists");
         } else {
            HashMap<String, String> confNameVsValue = new HashMap<>();
            confNameVsValue.put("ECTag", generateECTag());
            HashMap<String, Properties> nameVsProps = null;
            String generatedMSSQLPassword = generateMSSQLPassword();
            if (generatedMSSQLPassword != null) {
               nameVsProps = new HashMap<>();
               Properties mssqlProps = new Properties();
               nameVsProps.put("mssql", mssqlProps);
               mssqlProps.put("masterkey.password", generatedMSSQLPassword);
            }

            ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, nameVsProps, null, null);
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, ":: Exception in the ECTagGenerator::" + var17.getMessage());
      } finally {
         if (fos != null) {
            try {
               fos.close();
            } catch (Exception var16) {
               LOGGER.log(Level.SEVERE, "::Exception in the ECTagGenerator::" + var16.getMessage());
            }
         }
      }
   }

   public static String generateECTag() {
      String ecTag = null;

      try {
         StringBuilder sb = new StringBuilder();
         int tempKeyLength = 16;

         while (tempKeyLength-- != 0) {
            int character = new SecureRandom().nextInt("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".length() - 1);
            sb.append("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".charAt(character));
         }

         ecTag = sb.toString();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the generateECTag::" + var4.getMessage());
      }

      return ecTag;
   }

   public static String generateMSSQLPassword() {
      String mssqlPassword = null;

      try {
         StringBuilder sb = new StringBuilder();
         int tempKeyLength = 22;

         while (tempKeyLength-- != 0) {
            int character = new SecureRandom().nextInt("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".length() - 1);
            sb.append("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".charAt(character));
         }

         mssqlPassword = sb.toString();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the generateMSSQLPassword::" + var4.getMessage());
      }

      return mssqlPassword;
   }
}
