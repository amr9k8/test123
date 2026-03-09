package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.AbstractBackupHandler;
import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupErrors;
import com.adventnet.db.adapter.BackupRestoreConfigurations;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupRestoreUtil;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.BackupStatus;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.BackupDB;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.mickey.exception.PasswordException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MysqlBackupHandler extends AbstractBackupHandler implements MessageListener {
   private static final Logger LOGGER = Logger.getLogger(MysqlBackupHandler.class.getName());
   public static final int OS = OSCheckUtil.getOS();

   @Override
   protected void flushBuffers(Statement stmt) throws BackupRestoreException {
      try {
         LOGGER.log(Level.INFO, "Flush Binary Logs");
         stmt.execute("FLUSH LOGS");
      } catch (SQLException var3) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FLUSHING_LOGS, var3);
      }
   }

   public void onMessage(Object msg) {
      LOGGER.log(Level.INFO, "Entered into the onMessage of MysqlBackupHandler");
      LOGGER.log(Level.INFO, "No handling required for improper cleanup in MySQL Backup");
      LOGGER.log(Level.INFO, "Returning from the onMessage of MysqlBackupHandler");
   }

   @Override
   protected BackupResult doIncrementalBackup(BackupDBParams params) throws BackupRestoreException {
      boolean endsWithEZIP = params.zipFileName.endsWith(".ezip");
      LOGGER.log(Level.INFO, "Entered doIncrementalBackup :: [{0}]", params);
      BackupResult backupResult = null;

      try {
         backupResult = new BackupResult(params.zipFileName, params.backupFolder.getCanonicalPath());
      } catch (IOException var31) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var31);
      }

      backupResult.setBackupMode(params.backupMode);
      backupResult.setBackupType(params.backupType);
      backupResult.setBackupContentType(params.backupContentType);
      BackupStatus backupStatus = getBackupStatus(params);

      try {
         List<String> fileList = null;
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);
         String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysqlbinlog";
         if (!this.checkBinaryForIncrementalBackup()) {
            LOGGER.log(Level.SEVERE, "mysqlbinlog not found at :: {0}", mysqlPath);
            throw new BackupRestoreException(BackupErrors.INCREMENTAL_BINARY_NOT_FOUND);
         } else {
            String sqlFileName = params.zipFileName.substring(0, params.zipFileName.length() - (endsWithEZIP ? 4 : 3)) + "sql";
            String sqlFilePath = params.backupFolder + File.separator + sqlFileName;
            String fileDataFolder = System.getProperty("db.home") + File.separator + "data" + File.separator;
            List<String> fileNames = new ArrayList<>();
            fileNames.add(mysqlPath);
            List<String> binLogsList = this.getBINFileNames();

            for (int i = 0; i < binLogsList.size(); i++) {
               fileNames.add(fileDataFolder + binLogsList.get(i));
            }

            backupStatus.setDataFileCount(binLogsList.size());
            fileNames.add("--result-file=" + sqlFilePath);
            Connection c = null;
            Statement s = null;

            try {
               c = this.dataSource.getConnection();
               s = c.createStatement();
               String lastBinFile = this.getLastBINFileName();
               String nextBinFile = this.getNextBINFileName();
               this.flushBuffers(s);
               this.executeCommand(fileNames);
               backupStatus.setLastDataFileName(lastBinFile);
               params.lastDataFileName = lastBinFile;
               this.purgeLogs(s, nextBinFile);
            } catch (SQLException var29) {
               throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_CONNECTION, var29);
            } catch (Exception var30) {
               throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var30);
            } finally {
               if (s != null) {
                  try {
                     s.close();
                  } catch (Exception var28) {
                     var28.printStackTrace();
                  }
               }

               if (c != null) {
                  try {
                     c.close();
                  } catch (Exception var27) {
                     var27.printStackTrace();
                  }
               }
            }

            this.deleteBinlogQuery(sqlFilePath);
            File tempBackupDir = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""));
            LOGGER.log(Level.INFO, "Created directory [{0}] :: {1}", new Object[]{tempBackupDir, tempBackupDir.mkdirs()});
            File indexFile = this.generateIndexFile(params, backupStatus);
            List<String> var35 = new ArrayList();
            var35.add(sqlFilePath);
            var35.add(indexFile.getAbsolutePath());
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);
            this.zip(params.backupFolder, params.zipFileName, params.backupFolder, false, false, var35, null, params.archivePassword, params.archiveEncAlgo);
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
            params.backupSize = new File(params.backupFolder, params.zipFileName).length();
            params.backupEndTime = System.currentTimeMillis();
            params.lastIncrementalBackupEndTime = params.backupEndTime;
            backupResult.setBackupSize(params.backupSize);
            backupResult.setStartTime(params.backupStartTime);
            backupResult.setEndTime(params.backupEndTime);
            var35.add(tempBackupDir.getAbsolutePath());
            backupResult.setFilesToBeCleaned(var35);
            backupResult.setBackupStatus(backupStatus.getStatus());
            backupResult.calculateDuration();
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
            backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
            LOGGER.log(Level.INFO, "Exiting doIncrementalBackup with backupResult :: {0}", backupResult);
            return backupResult;
         }
      } catch (BackupRestoreException var33) {
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         backupResult.setBackupStatus(backupStatus.getStatus());
         throw var33;
      }
   }

   @Override
   protected BackupResult doFullBackup(BackupDBParams params) throws BackupRestoreException {
      boolean endsWithEZIP = params.zipFileName.endsWith(".ezip");
      LOGGER.log(Level.INFO, "Entered doFullBackup :: [{0}]", params);
      boolean isBundled = this.dbAdapter.isBundledDB();
      boolean isLoopBackAddress = ((MysqlDBAdapter)this.dbAdapter).isLoopbackAddress();
      String myCnf = System.getProperty("db.home") + File.separator + "bin" + File.separator + "my.cnf";
      if (!isBundled && BackupDB.BACKUP_DB_USING_SCRIPTS) {
         LOGGER.log(Level.WARNING, "Binary Backup not supported for Installed DB. Instead backing up by Dump (Tables) Method");
         params.backupContentType = BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP;
         return this.doTableBackup(params);
      } else {
         if (!isBundled && !OSCheckUtil.isWindows(OS) && isLoopBackAddress) {
            File f = new File(myCnf);
            if (!f.exists()) {
               LOGGER.log(Level.SEVERE, "Backup failed for Installed DB. Required file my.cnf not found at :: [{0}]", myCnf);
               throw new BackupRestoreException(BackupErrors.INSTALLED_DB_CONF_FILE_NOT_FOUND);
            }
         }

         BackupResult backupResult = null;

         try {
            backupResult = new BackupResult(params.zipFileName, params.backupFolder.getCanonicalPath());
         } catch (IOException var41) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var41);
         }

         backupResult.setBackupMode(params.backupMode);
         backupResult.setBackupType(params.backupType);
         backupResult.setBackupContentType(params.backupContentType);
         BackupStatus backupStatus = getBackupStatus(params);

         try {
            List<String> fileList = null;
            Properties properties = this.dbAdapter.getDBProps();
            String username = properties.getProperty("username");
            String password = properties.getProperty("password", "");
            String url = properties.getProperty("url");
            if (url.contains("?")) {
               url = url.substring(0, url.indexOf("?"));
            }

            String hostName = (String)properties.get("Server");
            String sockPath = System.getProperty("db.home") + File.separator + "tmp" + File.separator + "mysql.sock";
            String database = url.substring(url.lastIndexOf("/") + 1, url.length());
            Integer port = (Integer)properties.get("Port");
            File dir = params.backupFolder;
            if (!dir.exists()) {
               LOGGER.log(Level.INFO, "Directory [{0}] doesnot exist. Creating directory.", dir);
               dir.mkdir();
            }

            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);
            String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysqldump";
            if (!this.checkBinaryForFullBackup()) {
               LOGGER.log(Level.SEVERE, "mysqldump not found at :: {0}", mysqlPath);
               throw new BackupRestoreException(BackupErrors.FULL_BINARY_NOT_FOUND);
            } else {
               String sqlFileName = params.zipFileName.substring(0, params.zipFileName.length() - (endsWithEZIP ? 4 : 3)) + "sql";
               String sqlFilePath = params.backupFolder + File.separator + sqlFileName;
               String lastBinLog = null;
               String nextBinLog = null;
               Connection c = null;
               Statement s = null;

               try {
                  c = this.dataSource.getConnection();
                  s = c.createStatement();
                  List<String> commandList = new ArrayList<>();
                  if (params.backupMode == BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP) {
                     lastBinLog = this.getLastBINFileName();
                     nextBinLog = this.getNextBINFileName();
                     this.flushBuffers(s);
                  }

                  commandList.add(mysqlPath);
                  if (isLoopBackAddress && !isBundled && !OSCheckUtil.isWindows(OS)) {
                     commandList.add("--defaults-file=" + myCnf);
                  } else {
                     commandList.add("--no-defaults");
                  }

                  commandList.add("--quick");
                  commandList.add("--user=" + username);
                  commandList.add("--password=" + password);
                  commandList.add("--port=" + port);
                  commandList.add("--host=" + hostName);
                  if (isBundled && !OSCheckUtil.isWindows(OS)) {
                     commandList.add("-S");
                     commandList.add(sockPath);
                  }

                  commandList.add("-B");
                  commandList.add(database);
                  commandList.add("--hex-blob");
                  commandList.add("--add-drop-database");
                  if (params.backupMode == BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP) {
                     commandList.add("--single-transaction");
                     commandList.add("--master-data");
                  }

                  commandList.add("--result-file=" + sqlFilePath);
                  this.executeCommand(commandList);
                  if (params.backupMode == BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP) {
                     this.purgeLogs(s, nextBinLog);
                  }
               } catch (SQLException var42) {
                  throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_CONNECTION, var42);
               } catch (Exception var43) {
                  throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var43);
               } finally {
                  if (s != null) {
                     try {
                        s.close();
                     } catch (Exception var39) {
                        var39.printStackTrace();
                     }
                  }

                  if (c != null) {
                     try {
                        c.close();
                     } catch (Exception var38) {
                        var38.printStackTrace();
                     }
                  }
               }

               File tempBackupDir = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""));
               LOGGER.log(Level.INFO, "Created directory [{0}] :: {1}", new Object[]{tempBackupDir, tempBackupDir.mkdirs()});
               File indexFile = this.generateIndexFile(params, backupStatus);
               backupStatus.setLastDataFileName(lastBinLog);
               params.lastDataFileName = lastBinLog;
               List<String> var48 = new ArrayList();
               var48.add(sqlFilePath);
               var48.add(indexFile.getAbsolutePath());

               try {
                  var48.add(BackupRestoreUtil.getDynamicColumnsInfoFileLocation(tempBackupDir.getAbsolutePath()));
               } catch (Exception var40) {
                  throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_DYNAMIC_COLUMN_FILE, var40);
               }

               var48.add(this.getConfFilesLocation(tempBackupDir));
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);
               this.zip(params.backupFolder, params.zipFileName, params.backupFolder, false, false, var48, null, params.archivePassword, params.archiveEncAlgo);
               params.backupSize = new File(params.backupFolder, params.zipFileName).length();
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
               params.backupEndTime = System.currentTimeMillis();
               params.lastFullBackupStartTime = params.backupStartTime;
               backupResult.setBackupSize(params.backupSize);
               backupResult.setStartTime(params.backupStartTime);
               var48.add(tempBackupDir.getAbsolutePath());
               backupResult.setFilesToBeCleaned(var48);
               backupResult.setEndTime(params.backupEndTime);
               backupResult.calculateDuration();
               backupStatus.setBackupEndTime(params.backupEndTime);
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
               backupResult.setBackupStatus(backupStatus.getStatus());
               LOGGER.log(Level.INFO, "Exiting doFullBackup with backupResult :: {0}", backupResult);
               return backupResult;
            }
         } catch (BackupRestoreException var45) {
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
            backupResult.setBackupStatus(backupStatus.getStatus());
            throw var45;
         }
      }
   }

   private void deleteBinlogQuery(String incBackupFileName) {
      try {
         LOGGER.log(Level.INFO, "Deleting BINLOG query");
         File inputFile = new File(incBackupFileName);
         File tempFile = new File("myTempFile.txt");
         BufferedReader reader = new BufferedReader(new FileReader(inputFile));
         BufferedWriter writer = new BufferedWriter(new FileWriter(tempFile));
         String lineToRemove = "BINLOG '";

         String currentLine;
         while ((currentLine = reader.readLine()) != null) {
            String trimmedLine = currentLine.trim();
            if (trimmedLine.equals(lineToRemove)) {
               currentLine = reader.readLine();
               if (currentLine != null) {
                  currentLine.trim();
               }

               currentLine = reader.readLine();
               if (currentLine != null) {
                  currentLine.trim();
               }

               currentLine = reader.readLine();
               if (currentLine != null) {
                  currentLine.trim();
               }
            } else {
               writer.write(currentLine + "\n");
            }
         }

         reader.close();
         inputFile.delete();
         writer.close();
         tempFile.renameTo(inputFile);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   private void purgeLogs(Statement s, String binFileName) {
      try {
         LOGGER.log(Level.INFO, "Purging Binary Logs");
         s.execute("PURGE BINARY LOGS TO '" + binFileName + "'");
      } catch (SQLException var4) {
         var4.printStackTrace();
      }
   }

   @Override
   protected File generateIndexFile(BackupDBParams params, BackupStatus status) throws BackupRestoreException {
      Properties properties = this.dbAdapter.getDBProps();
      String password = properties.getProperty("password", "");
      String url = properties.getProperty("url");
      if (url.contains("?")) {
         url = url.substring(0, url.indexOf("?"));
      }

      String database = url.substring(url.lastIndexOf("/") + 1, url.length());
      Properties p = this.generateIndexProperties(params, status);

      try {
         if (this.dbAdapter.isBundledDB()) {
            p.setProperty("arch", this.dbAdapter.getDBInitializer().getDBArchitecture() + "");
            p.setProperty("dbversion", this.dbAdapter.getDBInitializer().getVersion());
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      try {
         password = PersistenceUtil.getDBPasswordProvider().getEncryptedPassword(password);
      } catch (PasswordException | PersistenceException var12) {
         var12.printStackTrace();
         throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_PASSWORD);
      }

      p.setProperty("uid", password);
      p.setProperty("uname", CryptoUtil.encrypt(database));
      File tempBackupDir = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""));
      File indexFile = null;
      if (params.backupType == BackupRestoreConfigurations.BACKUP_TYPE.FULL_BACKUP) {
         indexFile = new File(tempBackupDir, "full_index.props");
      } else {
         indexFile = new File(tempBackupDir, "incremental_index.props");
      }

      try {
         FileUtils.writeToFile(indexFile, p, "backup_index_props");
         LOGGER.log(Level.INFO, indexFile.getName() + " file generated for the backup");
      } catch (IOException var11) {
         LOGGER.log(Level.SEVERE, "Error while writing into property file");
         throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUP_INDEX_PROPS, var11);
      }

      sendBackupStatusNotification(status, BackupRestoreConfigurations.BACKUP_STATUS.INDEXFILE_GENERATED_FOR_BACKUP);
      return indexFile;
   }

   protected void executeCommand(List<String> commandList) throws BackupRestoreException {
      try {
         this.executeCommand(commandList, null, null);
      } catch (BackupRestoreException var6) {
         int index = -1;

         for (String str : commandList) {
            if (str.startsWith("--password")) {
               index = commandList.indexOf(str);
               break;
            }
         }

         if (index != -1) {
            commandList.set(index, "--password=********");
         }

         LOGGER.log(Level.SEVERE, "Unable to execute command ", commandList);
         throw var6;
      }
   }

   public boolean isLogBinEnabledInMysql(boolean isBundled) throws IOException {
      boolean enabled = false;
      LOGGER.log(Level.FINE, "Entered isLogBinEnabledInMysql method");
      if (isBundled) {
         if (!BackupDB.BACKUP_DB_USING_SCRIPTS) {
            String scriptFileName = SERVER_HOME + File.separator + "bin" + File.separator;
            if (OSCheckUtil.isWindows(OS)) {
               scriptFileName = scriptFileName + "startDB.bat";
            } else {
               scriptFileName = scriptFileName + "startDB.sh";
            }

            File mysqlStartFile = new File(scriptFileName);
            if (!mysqlStartFile.exists()) {
               LOGGER.log(Level.WARNING, "startDB :: [{0}] file doesnot exists hence returning disable", mysqlStartFile);
               return false;
            }

            FileReader fr = new FileReader(mysqlStartFile);
            BufferedReader br = new BufferedReader(fr);
            String word = "--log-bin";

            String s;
            while ((s = br.readLine()) != null) {
               int t1 = s.indexOf(word);
               if (t1 != -1) {
                  enabled = true;
               }
            }

            br.close();
            fr.close();
            if (!enabled) {
               LOGGER.log(
                  Level.SEVERE,
                  "OnlineBackup schedule will be disabled since the log-bin is not enabled during DB startup. To enable include --log-bin (after --no-defaults) in startDB script file"
               );
               enabled = false;
            }
         } else {
            LOGGER.log(Level.INFO, "log-bin not necessary for script backup");
            enabled = true;
         }
      } else {
         Connection con = null;
         DataSet ds = null;

         try {
            con = this.dataSource.getConnection();
            String logBin = this.dbAdapter.getDBSystemProperty(con, "log_bin");
            if (logBin.equalsIgnoreCase("ON")) {
               enabled = true;
            } else {
               LOGGER.log(Level.SEVERE, "log-bin has to be enabled");
               enabled = false;
            }
         } catch (SQLException var25) {
            var25.printStackTrace();
         } catch (QueryConstructionException var26) {
            var26.printStackTrace();
         } finally {
            try {
               if (ds != null) {
                  ds.close();
               }
            } catch (SQLException var24) {
               var24.printStackTrace();
            }

            try {
               if (con != null) {
                  con.close();
               }
            } catch (SQLException var23) {
               var23.printStackTrace();
            }
         }
      }

      return enabled;
   }

   @Deprecated
   @Override
   protected BackupResult doTableBackup(BackupDBParams params) throws BackupRestoreException {
      boolean endsWithEZIP = params.zipFileName.endsWith(".ezip");
      LOGGER.log(Level.INFO, "Entered doFullBackup :: [{0}]", params);
      String myCnf = System.getProperty("db.home") + File.separator + "bin" + File.separator + "my.cnf";
      boolean isLoopBackAddress = ((MysqlDBAdapter)this.dbAdapter).isLoopbackAddress();
      boolean isBundled = this.dbAdapter.isBundledDB();
      if (!isBundled && !OSCheckUtil.isWindows(OS) && isLoopBackAddress) {
         File f = new File(myCnf);
         if (!f.exists()) {
            LOGGER.log(Level.SEVERE, "Backup failed for Installed DB. Required file my.cnf not found at :: [{0}]", myCnf);
            throw new BackupRestoreException(BackupErrors.INSTALLED_DB_CONF_FILE_NOT_FOUND);
         }
      }

      String backupDir = null;

      try {
         backupDir = params.backupFolder.getCanonicalPath();
      } catch (IOException var31) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var31);
      }

      String backupFile = params.zipFileName;
      LOGGER.log(Level.INFO, "backupDir :: [" + backupDir + "]");
      BackupStatus backupStatus = getBackupStatus(params);
      BackupResult backupResult = new BackupResult(backupFile, backupDir);
      backupResult.setBackupMode(params.backupMode);
      backupResult.setBackupContentType(params.backupContentType);

      try {
         String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysqldump";
         if (!this.checkBinaryForFullBackup()) {
            LOGGER.log(Level.SEVERE, "{0} is not bundled with the database. Hence backup is not possible.", mysqlPath);
            throw new BackupRestoreException(BackupErrors.DUMP_BINARY_NOT_FOUND);
         } else {
            String backupFileName = backupFile.substring(0, backupFile.lastIndexOf("."));
            String path = backupDir + File.separator + backupFileName;
            File file = new File(path);
            File zipFile = new File(path + (endsWithEZIP ? ".ezip" : ".zip"));
            if (!zipFile.exists() && !file.exists() && !file.isDirectory()) {
               file.mkdirs();
               if (this.backupRestoreHandler != null) {
                  String version = this.backupRestoreHandler.getCurrentVersion();
                  if (version == null) {
                     LOGGER.severe("Current version cannot be null. Provide proper version.");
                     sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                     backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                     return backupResult;
                  }

                  Properties versionProp = new Properties();
                  versionProp.put("handler", this.backupRestoreHandler.getClass().getName());
                  versionProp.put("version", version);

                  try {
                     FileUtils.writeToFile(new File(path + File.separator + "version.conf"), versionProp, "version properties");
                  } catch (IOException var30) {
                     throw new BackupRestoreException(BackupErrors.PROBLEM_WRITING_VERSION_PROPERTIES, var30);
                  }
               }

               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);
               backupResult.setStartTime(System.currentTimeMillis());
               LOGGER.log(Level.INFO, "BackingUp the DB ...");
               if (BackupDB.SHOW_STATUS) {
                  ConsoleOut.print("BackingUp the DB ...");
               }

               try {
                  List<String> tableList = this.getTableNamesForBackUp();
                  int size = tableList.size();
                  String[] tableNames = tableList.toArray(new String[0]);
                  Properties properties = this.dbAdapter.getDBProps();
                  String username = properties.getProperty("username");
                  String password = properties.getProperty("password", "");
                  String url = properties.getProperty("url");
                  if (url.contains("?")) {
                     url = url.substring(0, url.indexOf("?"));
                  }

                  String hostName = (String)properties.get("Server");
                  String sockPath = System.getProperty("db.home") + "/tmp/mysql.sock";
                  Integer port = (Integer)properties.get("Port");
                  String database = url.substring(url.lastIndexOf("/") + 1, url.length());
                  Properties props = new Properties();
                  List<String> commandList = new ArrayList<>();
                  commandList.add(mysqlPath);
                  if (isLoopBackAddress && !isBundled && !OSCheckUtil.isWindows(OS)) {
                     commandList.add("--defaults-file=" + myCnf);
                  } else {
                     commandList.add("--no-defaults");
                  }

                  commandList.add("--user=" + username);
                  commandList.add("--password=" + password);
                  commandList.add("--port=" + port);
                  commandList.add("--host=" + hostName);
                  if (isBundled && !OSCheckUtil.isWindows(OS)) {
                     commandList.add("-S");
                     commandList.add(sockPath);
                  }

                  commandList.add("--hex-blob");
                  commandList.add(database);

                  for (int i = 0; i < size; i++) {
                     if (!backupDBInProgress) {
                        LOGGER.log(Level.INFO, "backupDB is aborted" + path);
                        this.fileHandler.delete(new File[]{new File(path)});
                        sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                        backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                        return backupResult;
                     }

                     props.put("table" + i, tableNames[i]);
                     backupResult.addTable(tableNames[i]);
                     List<String> command = new ArrayList<>();
                     command.addAll(commandList);
                     command.add(tableNames[i]);
                     if (params.backupMode == BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP) {
                        command.add("--single-transaction");
                     }

                     command.add("-r");
                     if (OSCheckUtil.isWindows(OS)) {
                        command.add("\"" + path + "\\" + tableNames[i] + ".sql\"");
                     } else {
                        command.add(path + "/" + tableNames[i] + ".sql");
                     }

                     this.executeCommand(command);
                     LOGGER.log(Level.INFO, "Table " + i + " : " + tableNames[i]);
                     if (BackupDB.SHOW_STATUS) {
                        ConsoleOut.print(".");
                     }
                  }

                  this.addSpecXMLEntryToProps(props);
                  String oldCryptTag = PersistenceInitializer.getConfigurationValue("CryptTag") == null
                     ? "MLITE_ENCRYPT_DECRYPT"
                     : PersistenceInitializer.getConfigurationValue("CryptTag");
                  props.put("oldCryptTag", oldCryptTag);
                  FileUtils.writeToFile(new File(path + File.separator + "backuprestore.conf"), props, "backuprestore.conf mysql database");
               } catch (IOException var32) {
                  this.fileHandler.delete(new File[]{new File(path)});
                  LOGGER.log(Level.SEVERE, "Problem while writing spec.xml or backuprestore.conf");
                  throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUPRESTORE_PROPS, var32);
               } catch (Exception var33) {
                  this.fileHandler.delete(new File[]{new File(path)});
                  LOGGER.log(Level.SEVERE, "Unable to retrieve tables from DB");
                  if (BackupDB.SHOW_STATUS) {
                     ConsoleOut.println("Unable to retrieve tables from DB");
                  }

                  throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var33);
               }

               List<String> dirs = new ArrayList<>();
               dirs.add(path);
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);
               this.zip(params.backupFolder, backupFile, new File(path), false, true, null, null, params.archivePassword, params.archiveEncAlgo);
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
               this.fileHandler.delete(new File[]{new File(path)});
               params.backupSize = new File(params.backupFolder, params.zipFileName).length();
               LOGGER.log(Level.INFO, "Backup File {0}.zip", path);
               if (BackupDB.SHOW_STATUS) {
                  ConsoleOut.println("\nBackup File " + path + (endsWithEZIP ? ".ezip" : ".zip"));
               }

               backupResult.setBackupSize(params.backupSize);
               backupResult.setEndTime(System.currentTimeMillis());
               backupResult.calculateDuration();
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
               backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
               LOGGER.log(Level.INFO, "Exiting doTableBackup with backupResult :: {0}", backupResult);
               return backupResult;
            } else {
               LOGGER.log(Level.INFO, "Already a file/directory with this name [{0}.zip] is found. Take the backup after a minute.", path);
               throw new BackupRestoreException(BackupErrors.BACKUP_FILE_ALREADY_EXISTS);
            }
         }
      } catch (BackupRestoreException var34) {
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         backupResult.setBackupStatus(backupStatus.getStatus());
         throw var34;
      }
   }

   public boolean checkBinaryForFullBackup() {
      String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysqldump";
      LOGGER.log(Level.INFO, "mysqlPath :: {0}", mysqlPath);
      if (OSCheckUtil.isWindows(OS)) {
         mysqlPath = mysqlPath + ".exe";
      }

      return new File(mysqlPath).exists();
   }

   public boolean checkBinaryForIncrementalBackup() {
      String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysqlbinlog";
      if (OSCheckUtil.isWindows(OS)) {
         mysqlPath = mysqlPath + ".exe";
      }

      return new File(mysqlPath).exists();
   }

   private String getLastBINFileName() throws BackupRestoreException {
      String lastbinlog = null;
      List<String> binLogList = this.getBINFileNames();
      return binLogList.get(binLogList.size() - 1);
   }

   private List<String> getBINFileNames() throws BackupRestoreException {
      List<String> binLogList = new ArrayList<>();
      Connection con = null;
      DataSet ds = null;

      try {
         con = this.dataSource.getConnection();
         ds = RelationalAPI.getInstance().executeQuery("SHOW BINARY LOGS", con);

         while (ds.next()) {
            binLogList.add(ds.getAsString(1));
         }
      } catch (Exception var15) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_DB_LOG_FILE, var15);
      } finally {
         try {
            if (ds != null) {
               ds.close();
            }
         } catch (SQLException var14) {
            var14.printStackTrace();
         }

         try {
            if (con != null) {
               con.close();
            }
         } catch (SQLException var13) {
            var13.printStackTrace();
         }
      }

      return binLogList;
   }

   private String getNextBINFileName() throws BackupRestoreException {
      String nextBinFileName = null;
      String lastBinFileName = this.getLastBINFileName();
      String binFileNameWithoutExtension = lastBinFileName.substring(0, lastBinFileName.length() - 6);
      int binFileIndex = Integer.parseInt(lastBinFileName.substring(lastBinFileName.length() - 6, lastBinFileName.length()));
      return String.format("%s%06d", binFileNameWithoutExtension, ++binFileIndex);
   }

   public boolean isBinLogFormatRow() throws IOException {
      boolean enabled = false;
      LOGGER.log(Level.FINE, "Entered isBinLogFormatRow method");
      Connection con = null;

      try {
         con = this.dataSource.getConnection();
         String binLogFormat = this.dbAdapter.getDBSystemProperty(con, "binlog_format");
         if (binLogFormat.equalsIgnoreCase("ROW")) {
            enabled = true;
         } else {
            LOGGER.log(Level.SEVERE, "binlog_format should be ROW");
            enabled = false;
         }
      } catch (SQLException var14) {
         var14.printStackTrace();
      } catch (QueryConstructionException var15) {
         var15.printStackTrace();
      } finally {
         try {
            if (con != null) {
               con.close();
            }
         } catch (SQLException var13) {
            var13.printStackTrace();
         }
      }

      return enabled;
   }

   @Override
   public boolean isValid(Properties backupProps) throws BackupRestoreException {
      boolean isValid = false;
      boolean isBundled = false;
      boolean isDumpBackup = false;

      try {
         isBundled = this.dbAdapter.isBundledDB();
         isValid = this.isLogBinEnabledInMysql(isBundled);
         if (isValid && !isBundled) {
            isValid = this.isBinLogFormatRow();
         }
      } catch (IOException var6) {
         throw new BackupRestoreException(BackupErrors.DATABASE_BACKUP_MISCONFIGURED, var6);
      }

      isDumpBackup = backupProps.getProperty("backup.content.type").equals("dump");
      if (isDumpBackup) {
         if (!BackupDB.BACKUP_DB_USING_SCRIPTS) {
            LOGGER.log(Level.SEVERE, "Mysql Online Backup doesnot support table wise backup.");
            throw new BackupRestoreException(BackupErrors.UNSUPPORTED_BACKUP_TYPE);
         }

         if (!this.checkBinaryForFullBackup()) {
            LOGGER.log(Level.SEVERE, "mysqldump not found.");
            throw new BackupRestoreException(BackupErrors.DUMP_BINARY_NOT_FOUND);
         }
      }

      if (isValid) {
         if (!this.checkBinaryForFullBackup()) {
            LOGGER.log(Level.SEVERE, "mysqldump not found.");
            throw new BackupRestoreException(BackupErrors.FULL_BINARY_NOT_FOUND);
         }

         if (isBundled) {
            int fullBackupInterval = 0;
            if (backupProps.getProperty("fullbackup.interval") != null) {
               fullBackupInterval = Integer.parseInt(backupProps.getProperty("fullbackup.interval"));
               if (fullBackupInterval > 0 && !this.checkBinaryForIncrementalBackup()) {
                  LOGGER.log(Level.SEVERE, "mysqlbinlog not found.");
                  throw new BackupRestoreException(BackupErrors.INCREMENTAL_BINARY_NOT_FOUND);
               }
            }
         }
      }

      return isValid;
   }

   @Override
   public void cleanBackupConfigFiles() throws BackupRestoreException {
      LOGGER.log(Level.SEVERE, "Backup Schedule has been disabled. Clean the binlogs manually or disable log binning");
   }
}
