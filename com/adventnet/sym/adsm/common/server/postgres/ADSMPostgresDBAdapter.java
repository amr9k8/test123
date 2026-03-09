package com.adventnet.sym.adsm.common.server.postgres;

import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_STATUS;
import com.adventnet.db.adapter.postgres.PostgresDBAdapter;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.persistence.metadata.util.TemplateMetaHandler;
import com.adventnet.mfw.BackupDB;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.VersionHandler;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.util.OSCheckUtil;
import com.adventnet.sym.adsm.common.server.i18n.SystemResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.SystemResourceBundleHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.zoho.framework.utils.FileUtils;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;

public class ADSMPostgresDBAdapter extends PostgresDBAdapter {
   private static boolean backupDBInProgress = false;
   protected VersionHandler backupRestoreHandler = null;
   Logger logger = CommonUtil.getDefaultLogger();

   protected List<String> getTableNamesForBackUp() {
      List<String> tableList = new ArrayList<>();
      List<String> excludedTableList = DBUtil.getExcludedTableList();
      this.logger.log(Level.INFO, "ADSMPostgresDBAdapter :: getTableNamefor backup");

      try {
         for (Object tdObj : MetaDataUtil.getTableDefinitions()) {
            TableDefinition tDef = (TableDefinition)tdObj;
            if (!tDef.isTemplate()) {
               String tableName = tDef.getTableName();
               if (!tableList.contains(tableName)) {
                  tableList.add(tDef.getTableName());
               } else {
                  this.logger.log(Level.INFO, " Excluded Table List " + tableName);
               }
            } else {
               TemplateMetaHandler templateHandler = MetaDataUtil.getTemplateHandler(tDef.getModuleName());
               List<String> templateInstances = templateHandler.getTemplateInstancesForBackUp(tDef.getTableName());
               if (templateInstances != null) {
                  for (int k = 0; k < templateInstances.size(); k++) {
                     if (!tableList.contains(templateInstances.get(k))) {
                        tableList.add(templateInstances.get(k));
                     }
                  }
               }
            }
         }
      } catch (MetaDataException var9) {
         var9.printStackTrace();
      }

      this.logger.log(Level.INFO, "Total table list going to backup " + tableList.size());
      return tableList;
   }

   public void setUpDB(String connectionURL, String userName, String password) throws IOException {
      String dbHome = System.getProperty("db.home", System.getProperty("server.home") + File.separator + "pgsql");
      String pgctlPath = dbHome + File.separator + "bin" + File.separator + "pg_ctl.exe";

      try {
         super.setUpDB(connectionURL, userName, password);
      } catch (Exception var10) {
         var10.printStackTrace();

         try {
            String clientURL = "http://www.manageengine.com/products/self-service-password/adselfservice-plus-startup-failed.html";
            new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", clientURL).start();
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         if (System.getProperty("SERVER_HOME") == null) {
            System.setProperty("SERVER_HOME", "../");
         }

         SystemResourceBundle rb = new SystemResourceBundleHandler().getLocalizedBuildBundle();
         String errorMessage = MessageFormat.format(rb.getString("adssp.startup.stat_msg.check_antivirus_quarantined_this_file"), pgctlPath);
         JOptionPane.showMessageDialog(null, errorMessage, "Information", 1);
         throw new IOException(var10.getMessage());
      }
   }

   public int backupDB(String backupDir, String backupFile) throws Exception {
      if (backupDBInProgress) {
         this.logger.log(Level.WARNING, "Already a backup DB process is running.");
         return BACKUP_STATUS.BACKUP_PROCESS_IN_PROGRESS.getValue();
      } else {
         backupDBInProgress = true;

         try {
            String pgDumpPath = System.getProperty("db.home") + "/bin/pg_dump";
            boolean isWindows = OSCheckUtil.isWindows(OSCheckUtil.getOS());
            if (isWindows) {
               pgDumpPath = pgDumpPath + ".exe";
            }

            File file = new File(pgDumpPath);
            if (!file.exists()) {
               this.logger.log(Level.SEVERE, "{0} is not bundled with the database. Remote machine backup invoked.", pgDumpPath);
               return BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue();
            } else {
               backupFile = this.getBackUpFileName(backupFile);
               String path = backupDir + "/" + backupFile;
               file = new File(path);
               File zipFile = new File(path + ".zip");
               if (zipFile.exists() || file.exists() || file.isDirectory()) {
                  this.logger.log(Level.INFO, "Already a file/directory with this name [{0}.zip] is found. Take the backup after a minute.", path);
                  return BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue();
               } else {
                  file.mkdirs();
                  this.initVersionHandler(PersistenceInitializer.getConfigurationValue("VersionHandler"));
                  if (this.backupRestoreHandler != null) {
                     String version = this.backupRestoreHandler.getCurrentVersion();
                     if (version == null) {
                        this.logger.log(Level.SEVERE, "Current version cannot be null. Provide proper version.");
                        return BACKUP_STATUS.BACKUP_PROCESS_TERMINATED.getValue();
                     }

                     Properties versionProp = new Properties();
                     versionProp.put("handler", this.backupRestoreHandler.getClass().getName());
                     versionProp.put("version", version);
                     FileUtils.writeToFile(new File(path + File.separator + "version.conf"), versionProp, "version properties");
                  }

                  if (BackupDB.SHOW_STATUS) {
                     this.logger.log(Level.INFO, "Backup DB started...");
                  }

                  try {
                     List tableList = this.getTableNamesForBackUp();
                     String[] tableNames = tableList.toArray(new String[0]);
                     Properties properties = this.getDBProps();
                     String username = properties.getProperty("username");
                     String password = properties.getProperty("password", "");
                     String sock = System.getProperty("db.home") + "/tmp/";
                     String url = properties.getProperty("url");
                     if (url.contains("?")) {
                        url = url.substring(0, url.indexOf("?"));
                     }

                     String hostName = (String)properties.get("Server");
                     Integer port = (Integer)properties.get("Port");
                     String database = url.substring(url.lastIndexOf("/") + 1, url.length());
                     Properties props = new Properties();
                     int index = 0;
                     Properties envProp = new Properties();
                     envProp.setProperty("PGPASSWORD", password);

                     for (String tableName : tableNames) {
                        if (!backupDBInProgress) {
                           this.logger.log(Level.INFO, "backupDB is aborted" + path);
                           this.deleteFiles(path);
                           return BACKUP_STATUS.BACKUP_PROCESS_TERMINATED.getValue();
                        }

                        List<String> dumpcmd = new ArrayList<>();
                        props.put("table" + index, tableName);
                        dumpcmd.add(pgDumpPath);
                        dumpcmd.add("-U" + username);
                        if (!hostName.equals("localhost")) {
                           dumpcmd.add("-h");
                           dumpcmd.add(hostName);
                        } else {
                           String hostAddress = InetAddress.getByName(hostName).getHostAddress();
                           this.logger.log(Level.INFO, "hostAddress of localhost is {0}", hostAddress);
                           dumpcmd.add("-h");
                           dumpcmd.add(hostAddress);
                        }

                        dumpcmd.add("--port=" + port);
                        dumpcmd.add("-w");
                        dumpcmd.add("-t");
                        String dbSpecificTableName = this.sqlGen.getDBSpecificTableName(tableName);
                        dumpcmd.add(
                           isWindows && (!isWindows || isAutoQuoteEnabled || !dbSpecificTableName.equals(tableName))
                              ? "\\\"" + dbSpecificTableName + "\\\""
                              : dbSpecificTableName
                        );
                        if (DBUtil.getExcludedTableList().contains(tableName)) {
                           dumpcmd.add("--schema-only");
                        }

                        dumpcmd.add("-f");
                        dumpcmd.add(file.getCanonicalPath() + File.separator + tableName + ".sql");
                        dumpcmd.add(database);
                        ConsoleOut.println("Backing up: " + tableName);
                        Process process = this.executeCommand(dumpcmd, envProp);
                        String errorStreamString = null;
                        BufferedReader errStreamBuff = new BufferedReader(new InputStreamReader(process.getErrorStream()));

                        while ((errorStreamString = errStreamBuff.readLine()) != null) {
                           this.logger.log(Level.WARNING, errorStreamString);
                           errorStreamString = errorStreamString.toLowerCase(Locale.ENGLISH);
                           if (errorStreamString != null && !errorStreamString.contains(" ignored.")) {
                              throw new Exception("Error occured while backup " + tableName + " table :: ErrorStream message ::: " + errorStreamString);
                           }
                        }

                        errStreamBuff.close();
                        if (BackupDB.SHOW_STATUS) {
                           this.logger.log(Level.INFO, "Backup table name :: " + tableName);
                        }

                        index++;
                     }

                     this.addSpecXMLEntryToProps(props);
                     FileUtils.writeToFile(new File(path + File.separator + "backuprestore.conf"), props, "Backup Tables");
                  } catch (Exception var34) {
                     this.deleteFiles(path);
                     this.logger.log(Level.INFO, "Unable to retrieve tables from DB");
                     throw var34;
                  }

                  this.zip(path);
                  this.deleteFiles(path);
                  this.logger.log(Level.INFO, "Backup File {0}.zip", path);
                  if (BackupDB.SHOW_STATUS) {
                     this.logger.log(Level.INFO, "\nBackup File " + path + ".zip");
                  }

                  ConsoleOut.println("Postgres DB backup successfully");
                  return BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue();
               }
            }
         } catch (Exception var35) {
            var35.printStackTrace();
            return BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue();
         } finally {
            backupDBInProgress = false;
         }
      }
   }

   Process executeCommand(List<String> commandList, Properties envVariables) throws IOException {
      this.logger.log(Level.INFO, "Command to be executed {0} ", commandList);
      ProcessBuilder processBuilder = new ProcessBuilder(commandList);
      Map<String, String> environment = processBuilder.environment();
      if (envVariables != null) {
         Enumeration<Object> keys = envVariables.keys();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            environment.put(key, envVariables.getProperty(key));
         }
      }

      return processBuilder.start();
   }

   private String getBackUpFileName(String backupFile) {
      if (backupFile == null) {
         Date today = Calendar.getInstance().getTime();
         SimpleDateFormat formatter = new SimpleDateFormat("yyMMdd-HHmm");
         backupFile = formatter.format(today);
      }

      return backupFile;
   }

   protected void addSpecXMLEntryToProps(Properties props) throws Exception {
      FileInputStream fis = null;

      try {
         File specsFile = new File(System.getProperty("server.home") + "/Patch/specs.xml");
         if (specsFile.exists()) {
            props.setProperty("AllVersions", this.getAllVersions(specsFile));
         }
      } finally {
         if (fis != null) {
            fis.close();
         }
      }
   }

   protected void deleteFiles(String path) {
      try {
         File direc = new File(path);
         File[] files = direc.listFiles();

         for (int i = 0; i < files.length; i++) {
            if (files[i].isFile()) {
               boolean deleted = files[i].delete();
               if (!deleted) {
                  this.logger.log(Level.FINE, "Error occurred while deleting the file :: {0}", files[i].getName());
               }
            }
         }

         direc.delete();
      } catch (Exception var6) {
         ConsoleOut.println("error occurred while deleting :: " + var6);
      }
   }

   protected String getAllVersions(File specsFile) throws Exception {
      FileInputStream fis = null;

      String var6;
      try {
         fis = new FileInputStream(specsFile);
         byte[] b = new byte[4096];
         fis.read(b);
         String strFromSpecsFile = new String(b);
         String versionString = strFromSpecsFile.substring(strFromSpecsFile.indexOf(" AllVersions=") + 14, strFromSpecsFile.indexOf(" Versions=") - 1);
         var6 = versionString;
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      return var6;
   }

   protected void initVersionHandler(String versionHandler) throws BackupRestoreException {
      this.logger.log(Level.INFO, "BackUp/Restore Version handler :::: {0}", versionHandler);
      if (versionHandler != null) {
         try {
            this.backupRestoreHandler = (VersionHandler)Thread.currentThread().getContextClassLoader().loadClass(versionHandler).newInstance();
         } catch (Exception var3) {
            throw new BackupRestoreException(var3.getMessage(), var3);
         }
      }
   }
}
