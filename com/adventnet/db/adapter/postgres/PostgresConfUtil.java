package com.adventnet.db.adapter.postgres;

import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.RandomAccessFile;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Scanner;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PostgresConfUtil {
   private static final String CONF_RECORD_TEMPLATE = "@type@    @database@             @user@             @address@            @authmethodhost@";
   private static final String CONF_RECORD_PATTERN = "(\\w+)\\s*(\\w+)\\s*(\\w+)\\s*(\\p{Graph}+)\\s*([a-zA-Z0-9_-]+)";
   private static final Logger LOGGER = Logger.getLogger(PostgresConfUtil.class.getName());
   private static final String COMMENT_CHAR = "#";
   private static DefaultPostgresDBInitializer pgInitializer = null;
   private static String defaultAuthMode = "md5";
   private static final int ADDED = 1;
   private static final int MODIFIED = 0;
   private static final int REMOVED = -1;

   static void setDBInitializer(DefaultPostgresDBInitializer initializer) {
      pgInitializer = initializer;
   }

   static void setDefaultAuthMode(String authMode) {
      defaultAuthMode = authMode;
   }

   public static String getDefaultAuthMode() {
      return defaultAuthMode;
   }

   public static void grantAccessForHost(String hostName, boolean reloadConf) throws IOException {
      grantAccessForHost(hostName, null, null, null, null, reloadConf);
   }

   public static void grantAccessForHost(String hostName, String database, String user, String authMode, String type, boolean reloadConf) throws IOException {
      if (hostName == null) {
         throw new IllegalArgumentException("HostName cannot be null ");
      } else {
         boolean isModified = false;
         List<Properties> existingConfFileRecords = getExistingConfFileRecords();
         Properties confRec = null;
         int operation;
         if ((confRec = getExactMatchingRecord(existingConfFileRecords, hostName, database, authMode)) == null) {
            operation = 1;
            isModified = true;
            confRec = createDefaultRecord();
            confRec.put(PostgresConfUtil.HBAFields.ADDRESS, hostName);
         } else {
            operation = 0;
         }

         if (type != null && isExistingValueModified(confRec, PostgresConfUtil.HBAFields.TYPE, type)) {
            isModified = true;
            confRec.put(PostgresConfUtil.HBAFields.TYPE, type);
         }

         if (user != null && isExistingValueModified(confRec, PostgresConfUtil.HBAFields.USER, user)) {
            isModified = true;
            confRec.put(PostgresConfUtil.HBAFields.USER, user);
         }

         if (authMode != null && isExistingValueModified(confRec, PostgresConfUtil.HBAFields.AUTH_MODE, authMode)) {
            isModified = true;
            confRec.put(PostgresConfUtil.HBAFields.AUTH_MODE, authMode);
         }

         if (database != null && isExistingValueModified(confRec, PostgresConfUtil.HBAFields.DATABASE, database)) {
            isModified = true;
            confRec.put(PostgresConfUtil.HBAFields.DATABASE, database);
         }

         if (operation == 0) {
            LOGGER.log(Level.INFO, "Existing conf record [{0}]", getExactMatchingRecord(existingConfFileRecords, hostName, database));
         }

         LOGGER.log(Level.INFO, "New conf record [{0}]", confRec);
         if (isModified) {
            writeHbaRecords(confRec, operation, reloadConf);
         } else {
            LOGGER.warning("Both configurations are identical, hence ignoring overwrite pg_hba.conf file.");
         }
      }
   }

   public static void changeAuthModeForUnixSocket(String authMode, boolean reloadConf) throws IOException {
      String database = "all";
      String user = "all";
      String type = "local";
      String hostName = "";
      boolean isModified = false;
      List<Properties> existingConfFileRecords = getExistingConfFileRecords();
      Properties confRec = null;
      if ((confRec = getExactMatchingRecord(existingConfFileRecords, hostName, database)) == null) {
         throw new IllegalArgumentException("The record does not exist!!");
      } else {
         if (authMode != null && !authMode.trim().isEmpty() && isExistingValueModified(confRec, PostgresConfUtil.HBAFields.AUTH_MODE, authMode)) {
            isModified = true;
            confRec.put(PostgresConfUtil.HBAFields.AUTH_MODE, authMode);
         }

         if (isModified) {
            LOGGER.log(Level.INFO, "Existing conf record [{0}]", getExactMatchingRecord(existingConfFileRecords, hostName, database));
            writeHbaRecords(confRec, 0, reloadConf);
            LOGGER.log(Level.INFO, "New conf record [{0}]", confRec);
         } else {
            LOGGER.warning("Both configurations are identical, hence ignoring overwrite pg_hba.conf file.");
         }
      }
   }

   public static void revokeAccessForHost(String hostName, String database, boolean reloadConf) throws IOException {
      revokeAccessForHost(hostName, database, reloadConf, null);
   }

   public static void revokeAccessForHost(String hostName, String database, boolean reloadConf, String authMode) throws IOException {
      if (hostName == null) {
         throw new IllegalArgumentException("HostName cannot be null ");
      } else {
         List<Properties> existingConfFileRecords = getExistingConfFileRecords();
         Properties confRec = getExactMatchingRecord(existingConfFileRecords, hostName, database, authMode);
         if (confRec == null) {
            LOGGER.log(Level.INFO, "Unknown hostname[{0}] specified. Revoke Access operation ignored", hostName);
         } else {
            LOGGER.log(Level.INFO, "Removing conf record ::: {0}", confRec);
            writeHbaRecords(confRec, -1, reloadConf);
         }
      }
   }

   public static boolean isDefaultModeTrust(String hostName, String database) throws IOException {
      if (hostName == null) {
         throw new IllegalArgumentException("HostName cannot be null ");
      } else {
         List<Properties> existingConfFileRecords = getExistingConfFileRecords();
         Properties confRec = getExactMatchingRecord(existingConfFileRecords, hostName, database);
         if (confRec == null) {
            throw new IllegalArgumentException("Record not found");
         } else {
            LOGGER.log(Level.INFO, "Matching HBA Entry ::: {0}", confRec);
            return ((String)confRec.get(PostgresConfUtil.HBAFields.AUTH_MODE)).equalsIgnoreCase("trust");
         }
      }
   }

   public static Properties createDefaultRecord() {
      Properties defaultRecord = new Properties();
      defaultRecord.put(PostgresConfUtil.HBAFields.TYPE, "host");
      defaultRecord.put(PostgresConfUtil.HBAFields.DATABASE, "all");
      defaultRecord.put(PostgresConfUtil.HBAFields.USER, "all");
      defaultRecord.put(PostgresConfUtil.HBAFields.ADDRESS, "localhost");
      defaultRecord.put(PostgresConfUtil.HBAFields.AUTH_MODE, defaultAuthMode);
      return defaultRecord;
   }

   private static String constructHbaRecordAsString(Properties hbaRecord) {
      StringBuilder hbaRecBuff = new StringBuilder("@type@    @database@             @user@             @address@            @authmethodhost@");

      for (PostgresConfUtil.HBAFields key : PostgresConfUtil.HBAFields.values()) {
         String value = (String)hbaRecord.get(key);
         int tokenIndex = hbaRecBuff.indexOf(key.getTokenString());
         LOGGER.log(Level.FINE, "token {0} replaced to {1}", new Object[]{key.getTokenString(), value});
         hbaRecBuff.replace(tokenIndex, tokenIndex + key.getTokenString().length(), value);
      }

      return hbaRecBuff.toString();
   }

   private static synchronized void writeHbaRecords(Properties hbaRecord, int operation, boolean reloadConf) throws IOException {
      String confFileWithPath = pgInitializer.dbhome + File.separator + "data" + File.separator + "pg_hba.conf";
      FileOutputStream fos = null;
      OutputStreamWriter osw = null;
      BufferedWriter bw = null;
      FileReader fr = null;
      BufferedReader buffReader = null;
      File oldConfigFile = new File(confFileWithPath + ".old");
      String configFileChecksum = FileUtils.getDigest(confFileWithPath);
      if (configFileChecksum == null) {
         throw new IOException("Problem while getting checksum of pg_hba.conf file");
      } else {
         backupConfFile(new File(confFileWithPath), oldConfigFile);
         validateChecksum(new File(confFileWithPath), oldConfigFile);

         try {
            switch (operation) {
               case -1:
                  fos = new FileOutputStream(confFileWithPath);
                  osw = new OutputStreamWriter(fos);
                  bw = new BufferedWriter(osw);
                  fr = new FileReader(oldConfigFile);
                  buffReader = new BufferedReader(fr);
                  String line = null;

                  while ((line = buffReader.readLine()) != null) {
                     if (line.trim().length() != 0 && !line.startsWith("#")) {
                        Properties existingHbaRecord = parseHbaRecord(line);
                        if (line.startsWith("local") && existingHbaRecord.get(PostgresConfUtil.HBAFields.DATABASE).equals("all")) {
                           LOGGER.log(Level.SEVERE, "Configuration must not be removed ::: {0}", line);
                           LOGGER.log(Level.SEVERE, "Ignoring the REMOVE/MODIFY operation");
                        } else if (hbaRecord.get(PostgresConfUtil.HBAFields.ADDRESS)
                              .toString()
                              .equals(existingHbaRecord.get(PostgresConfUtil.HBAFields.ADDRESS))
                           && hbaRecord.get(PostgresConfUtil.HBAFields.DATABASE).toString().equals(existingHbaRecord.get(PostgresConfUtil.HBAFields.DATABASE))) {
                           if (operation != 0) {
                              LOGGER.log(Level.INFO, "Configuration removed ::: [{0}]", line);
                              continue;
                           }

                           line = constructHbaRecordAsString(hbaRecord);
                           LOGGER.log(Level.INFO, "Modified configuration ::: {0}", line);
                        }
                     }

                     bw.append(line);
                     bw.newLine();
                  }
                  break;
               case 0:
                  fos = new FileOutputStream(confFileWithPath);
                  osw = new OutputStreamWriter(fos);
                  bw = new BufferedWriter(osw);
                  fr = new FileReader(oldConfigFile);
                  buffReader = new BufferedReader(fr);
                  String line = null;

                  while ((line = buffReader.readLine()) != null) {
                     if (line.trim().length() != 0 && !line.startsWith("#")) {
                        Properties existingHbaRecord = parseHbaRecord(line);
                        if (hbaRecord.get(PostgresConfUtil.HBAFields.ADDRESS).toString().equals(existingHbaRecord.get(PostgresConfUtil.HBAFields.ADDRESS))
                           && hbaRecord.get(PostgresConfUtil.HBAFields.DATABASE).toString().equals(existingHbaRecord.get(PostgresConfUtil.HBAFields.DATABASE))) {
                           if (operation != 0) {
                              LOGGER.log(Level.INFO, "Configuration removed ::: [{0}]", line);
                              continue;
                           }

                           line = constructHbaRecordAsString(hbaRecord);
                           LOGGER.log(Level.INFO, "Modified configuration ::: {0}", line);
                        }
                     }

                     bw.append(line);
                     bw.newLine();
                  }
                  break;
               case 1:
                  boolean addNewLine = !newLineExists(new File(confFileWithPath));
                  fos = new FileOutputStream(confFileWithPath, true);
                  LOGGER.log(Level.INFO, "Adding conf record for host {0}", hbaRecord.get(PostgresConfUtil.HBAFields.ADDRESS));
                  if (addNewLine) {
                     fos.write(System.getProperty("line.separator").getBytes());
                  }

                  fos.write(constructHbaRecordAsString(hbaRecord).getBytes());
                  fos.write(System.getProperty("line.separator").getBytes());
            }
         } catch (IOException var16) {
            LOGGER.log(Level.WARNING, "Caught Exception while writing HBA records...", (Throwable)var16);
            backupConfFile(oldConfigFile, new File(confFileWithPath));
            if (!configFileChecksum.equalsIgnoreCase(FileUtils.getDigest(confFileWithPath))) {
               throw new IOException("Checksum mismatch while restoring from backup file", var16);
            }

            throw var16;
         } finally {
            if (bw != null) {
               bw.close();
            }

            if (osw != null) {
               osw.close();
            }

            if (fos != null) {
               fos.close();
            }

            if (buffReader != null) {
               buffReader.close();
            }

            if (fr != null) {
               fr.close();
            }
         }

         if (reloadConf && pgInitializer != null) {
            LOGGER.log(Level.INFO, "Reloading pg_hba.conf after modified configuration :: {0}", hbaRecord);
            reloadConf();
         } else {
            LOGGER.log(Level.INFO, "reloadConf ::: {0} || pgInitializer initialized ::: {1}", new Object[]{reloadConf, pgInitializer != null});
            LOGGER.log(Level.SEVERE, "Reload configuration step skipped.");
         }
      }
   }

   private static void backupConfFile(File sourceFile, File backupFile) throws IOException {
      if (!backupFile.exists()) {
         LOGGER.log(Level.INFO, "Creating pg_hba.conf.old file :: {0}", backupFile.createNewFile() ? "Success" : "Failure");
      } else {
         LOGGER.log(Level.INFO, "Deleting old backup pg_hba.conf file :: {0}", backupFile.delete() ? "Success" : "Failure");
      }

      FileUtils.copyFile(sourceFile, backupFile);
   }

   private static void validateChecksum(File sourceFile, File backupFile) throws IOException {
      String configFileMD5 = FileUtils.getDigest(sourceFile.getAbsolutePath());
      String backupConfigFileMD5 = FileUtils.getDigest(backupFile.getAbsolutePath());
      if (configFileMD5 == null || !configFileMD5.equalsIgnoreCase(backupConfigFileMD5)) {
         throw new IOException("Checksum mismatch between source file and backup file");
      }
   }

   private static List<Properties> getExistingConfFileRecords() throws FileNotFoundException, IOException {
      List<Properties> existingRecords = new ArrayList<>();
      BufferedReader buff = null;

      Object var8;
      try {
         buff = new BufferedReader(new FileReader(pgInitializer.dbhome + File.separator + "data" + File.separator + "pg_hba.conf"));
         String line = null;

         while ((line = buff.readLine()) != null) {
            if (!line.startsWith("#") && !line.trim().equals("")) {
               Properties record = parseHbaRecord(line);
               existingRecords.add(record);
            }
         }

         var8 = existingRecords;
      } finally {
         if (buff != null) {
            buff.close();
         }
      }

      return (List<Properties>)var8;
   }

   private static Properties parseHbaRecord(String line) {
      Properties record = new Properties();
      Scanner s = new Scanner(line);
      String findInLine = s.findInLine("(\\w+)\\s*(\\w+)\\s*(\\w+)\\s*(\\p{Graph}+)\\s*([a-zA-Z0-9_-]+)");
      StringTokenizer token = new StringTokenizer(findInLine, " \t", false);
      int index = 0;

      for (PostgresConfUtil.HBAFields[] values = PostgresConfUtil.HBAFields.values(); token.hasMoreTokens(); index++) {
         String tokStr = token.nextToken();
         record.put(values[index], tokStr);
      }

      if (record.get(PostgresConfUtil.HBAFields.AUTH_MODE) == null) {
         record.put(PostgresConfUtil.HBAFields.AUTH_MODE, record.get(PostgresConfUtil.HBAFields.ADDRESS));
         record.put(PostgresConfUtil.HBAFields.ADDRESS, "");
      }

      LOGGER.log(Level.FINE, "conf record ::: {0}", record);
      s.close();
      return record;
   }

   private static boolean isExistingValueModified(Properties prop, PostgresConfUtil.HBAFields field, String newValue) {
      return !((String)prop.get(field)).equals(newValue);
   }

   private static Properties getExactMatchingRecord(List<Properties> existingRecords, String address, String database) {
      return getExactMatchingRecord(existingRecords, address, database, null);
   }

   private static Properties getExactMatchingRecord(List<Properties> existingRecords, String address, String database, String authMode) {
      Properties exactMatch = null;

      for (int i = 0; i < existingRecords.size(); i++) {
         Properties temp = existingRecords.get(i);
         if (((String)temp.get(PostgresConfUtil.HBAFields.ADDRESS)).equals(address) && ((String)temp.get(PostgresConfUtil.HBAFields.DATABASE)).equals(database)
            )
          {
            if (authMode == null) {
               return temp;
            }

            if (authMode != null && ((String)temp.get(PostgresConfUtil.HBAFields.AUTH_MODE)).equals(authMode)) {
               return temp;
            }
         }
      }

      return exactMatch;
   }

   public static void reloadConf() throws IOException {
      if (pgInitializer != null) {
         LOGGER.info("Going to reload conf");
         Process reloadProcess = pgInitializer.executePgCtlUtility(5432, null, "reload");
         pgInitializer.dump(reloadProcess, LOGGER, null, null);

         try {
            reloadProcess.waitFor();
         } catch (InterruptedException var2) {
            LOGGER.log(Level.WARNING, var2.getMessage(), (Throwable)var2);
         }
      }
   }

   public static List<Properties> getAllTrustModeRecords() throws IOException {
      List<Properties> trustedModeRecords = new ArrayList<>();
      List<Properties> existingConfFileRecords = getExistingConfFileRecords();

      for (int i = 0; i < existingConfFileRecords.size(); i++) {
         Properties temp = existingConfFileRecords.get(i);
         if (((String)temp.get(PostgresConfUtil.HBAFields.AUTH_MODE)).equals("trust")) {
            trustedModeRecords.add((Properties)temp.clone());
         }
      }

      return trustedModeRecords;
   }

   public static void changeAuthModeToMD5(Properties property) throws IOException {
      if (property == null || property.isEmpty()) {
         throw new IllegalArgumentException("property object cannot be null / empty");
      } else if (property.get(PostgresConfUtil.HBAFields.AUTH_MODE) != null && !property.get(PostgresConfUtil.HBAFields.AUTH_MODE).toString().isEmpty()) {
         if (!property.get(PostgresConfUtil.HBAFields.AUTH_MODE).toString().equals("md5")) {
            revokeAccessForHost(
               (String)property.get(PostgresConfUtil.HBAFields.ADDRESS),
               (String)property.get(PostgresConfUtil.HBAFields.DATABASE),
               false,
               (String)property.get(PostgresConfUtil.HBAFields.AUTH_MODE)
            );
            grantAccessForHost(
               (String)property.get(PostgresConfUtil.HBAFields.ADDRESS),
               (String)property.get(PostgresConfUtil.HBAFields.DATABASE),
               (String)property.get(PostgresConfUtil.HBAFields.USER),
               "md5",
               (String)property.get(PostgresConfUtil.HBAFields.TYPE),
               true
            );
         }
      } else {
         throw new IllegalArgumentException("AUTH MODE is null or empty");
      }
   }

   public static void changeAuthMode(String authMode, boolean reloadConf) throws FileNotFoundException, IOException {
      boolean isAuthModeModified = false;

      try {
         List<Properties> existingConfFileRecords = getExistingConfFileRecords();
         if (!Objects.equals(authMode, "md5") && !Objects.equals(authMode, "scram-sha-256")) {
            throw new IllegalArgumentException("AUTH MODE can either be md5 or scram-sha-256");
         }

         for (Properties confRec : existingConfFileRecords) {
            boolean isModified = false;
            if (isExistingValueModified(confRec, PostgresConfUtil.HBAFields.AUTH_MODE, authMode)) {
               isModified = true;
               confRec.put(PostgresConfUtil.HBAFields.AUTH_MODE, authMode);
            }

            if (isModified) {
               if (!isAuthModeModified) {
                  isAuthModeModified = true;
               }

               writeHbaRecords(confRec, 0, false);
            }
         }
      } finally {
         if (isAuthModeModified && reloadConf && pgInitializer != null) {
            LOGGER.log(Level.INFO, "Reloading pg_hba.conf after modifying authMode in pg_hba.conf");
            reloadConf();
         } else {
            LOGGER.log(Level.INFO, "reloadConf ::: {0} || pgInitializer initialized ::: {1}", new Object[]{reloadConf, pgInitializer != null});
            LOGGER.log(Level.SEVERE, "Reload configuration step skipped.");
         }
      }
   }

   public static final String getSystemIdentifier(File dbHomeDirectory) throws Exception {
      return getDetail(dbHomeDirectory, "system identifier");
   }

   public static final Integer getTimeLineID(File dbHomeDirectory) throws Exception {
      return Integer.parseInt(getDetail(dbHomeDirectory, " TimeLineID"));
   }

   private static final String getDetail(File dbHomeDirectory, String key) throws Exception {
      String binDir = Paths.get(dbHomeDirectory.getPath(), "bin", "pg_controldata" + (OSCheckUtil.isWindows(OSCheckUtil.getOS()) ? ".exe" : "")).toString();
      String dataDir = Paths.get(dbHomeDirectory.getPath(), "data").toString();
      if (!new File(binDir).exists()) {
         throw new IOException("pg_controldata doesn't exists at " + binDir);
      } else if (!new File(dataDir).exists()) {
         throw new IOException("data directory doesn't exists at " + binDir);
      } else {
         String systemIdentifier = null;
         Process process = null;

         try {
            ProcessBuilder processBuilder = new ProcessBuilder(binDir, dataDir);
            processBuilder.redirectErrorStream(true);
            process = processBuilder.start();
            process.waitFor();

            try (BufferedReader inputStreamBuff = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
               String line = null;

               while ((line = inputStreamBuff.readLine()) != null) {
                  if (line.trim().contains(key)) {
                     LOGGER.log(Level.INFO, line);
                     systemIdentifier = line.substring(line.indexOf(":") + 1).trim();
                  }
               }
            }
         } finally {
            if (process != null) {
               process.destroy();
            }
         }

         return systemIdentifier;
      }
   }

   private static boolean newLineExists(File file) throws IOException {
      boolean var6;
      try (RandomAccessFile fileHandler = new RandomAccessFile(file, "r")) {
         long fileLength = fileHandler.length() - 1L;
         if (fileLength < 0L) {
            return true;
         }

         fileHandler.seek(fileLength);
         byte readByte = fileHandler.readByte();
         if (readByte == 10 || readByte == 13) {
            return true;
         }

         var6 = false;
      }

      return var6;
   }

   public static enum HBAFields {
      TYPE("@type@"),
      DATABASE("@database@"),
      USER("@user@"),
      ADDRESS("@address@"),
      AUTH_MODE("@authmethodhost@");

      private String tokPattern;

      private HBAFields(String pattern) {
         this.tokPattern = pattern;
      }

      public String getTokenString() {
         return this.tokPattern;
      }
   }
}
