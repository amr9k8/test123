package com.adventnet.persistence.migration;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.internal.AppResources;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultConfigurationUpdater implements ConfigurationUpdater {
   private static Logger logger = Logger.getLogger(ConfigurationUpdater.class.getName());
   private List<String> filesInPPM;
   private ConfigChangeListener configChangeListener;
   private ConfigurationParser cp;
   private static String server_home = AppResources.SERVER_HOME;

   private void loadConfigurationParser(String confDir, String backupConfDir) throws Exception {
      String fileToBeLoaded = backupConfDir + File.separator + "Persistence" + File.separator + "persistence-configurations.xml";
      if (!new File(fileToBeLoaded).exists()) {
         fileToBeLoaded = confDir + File.separator + "Persistence" + File.separator + "persistence-configurations.xml";
      }

      this.cp = new ConfigurationParser(fileToBeLoaded);
   }

   @Override
   public void applyDBParamsChange(String confDir, String backupConfDir, String listenerClass, boolean overwrite, List<String> filesInPPM) throws Exception {
      this.filesInPPM = filesInPPM;
      if (this.cp == null) {
         this.loadConfigurationParser(confDir, backupConfDir);
      }

      String[] dbs = new String[]{"mysql", "mssql", "postgres", "firebird"};

      for (int i = 0; i < dbs.length; i++) {
         String dbName = dbs[i];
         File productOldFile = new File(confDir + dbName + "_database_params_old.conf");
         File productNewFile = new File(confDir + dbName + "_database_params_new.conf");
         File oldParamsFile = new File(confDir + "database_params.conf");
         if (productOldFile.exists() && productNewFile.exists()) {
            File backupFile = new File(backupConfDir + dbName + "_database_params.conf");
            if (backupFile.exists()) {
               throw new UnsupportedOperationException("DB specific database params file should not be present in PPM.");
            }

            if (!filesInPPM.contains("conf/" + dbName + "_database_params_old.conf") || !filesInPPM.contains("conf/" + dbName + "_database_params_new.conf")) {
               logger.log(Level.INFO, "Deleting product's old and new files files which were not deleted during previous installation.");
               productOldFile.delete();
               productNewFile.delete();
               return;
            }

            DBAdapter dbAdapter = this.getDBAdapter(dbName, this.cp);
            File customerFile = new File(confDir + dbName + "_database_params.conf");
            this.copyFile(customerFile.getAbsolutePath(), backupConfDir + dbName + "_database_params.conf");
            DBParamsChanges dbPropsChangeObj = new DBParamsChanges();
            dbPropsChangeObj.setDBName(dbName);
            dbPropsChangeObj.setProductOldFile(productOldFile);
            dbPropsChangeObj.setProductNewFile(productNewFile);
            dbPropsChangeObj.setCustomerFile(customerFile);
            Properties mergedProps = this.getMergedDBProps(dbPropsChangeObj, dbAdapter);
            dbPropsChangeObj.setMergedProps(mergedProps);
            if (this.configChangeListener == null) {
               this.configChangeListener = (ConfigChangeListener)Thread.currentThread().getContextClassLoader().loadClass(listenerClass).newInstance();
            }

            if (this.configChangeListener.handleDBPropChanges(dbPropsChangeObj)) {
               this.writeDBParamsFile(dbPropsChangeObj.getCustomerFile(), dbPropsChangeObj.getMergedProps());
            }

            productOldFile.delete();
            productNewFile.delete();
         } else if (oldParamsFile.exists()) {
            String db = this.cp.getConfigurationValue("DBName");
            String dbSpecificParamsFilePath = confDir + db + "_database_params.conf";
            File dbSpecificParamsFile = new File(dbSpecificParamsFilePath);
            if (dbSpecificParamsFile.exists()) {
               this.copyFile(oldParamsFile.getCanonicalPath(), dbSpecificParamsFilePath);
               this.copyFile(oldParamsFile.getCanonicalPath(), backupConfDir + "database_params.conf");
               File oldDBParamsHandleFile = new File(backupConfDir + "olddbparams.handled");
               oldDBParamsHandleFile.createNewFile();
               oldParamsFile.delete();
            }
         }
      }
   }

   @Override
   public void applyPersistenceConfChanges(String confDir, String backupConfDir, String listenerClass) throws Exception {
      if (this.cp == null) {
         this.loadConfigurationParser(confDir, backupConfDir);
      }

      File backupPersConf = new File(backupConfDir + File.separator + "Persistence" + File.separator + "persistence-configurations.xml");
      if (backupPersConf.exists()) {
         String defaultPath = server_home + File.separator + "conf" + File.separator + "customer-config.xml";
         File customerConfig = new File(defaultPath);
         if (customerConfig.exists()) {
            logger.log(Level.INFO, "Customer config file exists, hence creation is skipped");
         } else {
            logger.log(Level.INFO, "Creating customer specific config file using values from framework's conf file in the backup folder");
            File customerConfigHandleFile = new File(backupConfDir + "customerconfig.handled");
            customerConfigHandleFile.createNewFile();
            HashMap<String, String> nameVsValue = new HashMap<>();
            nameVsValue.put("DBName", this.cp.getConfigurationValue("DBName"));
            nameVsValue.put("DSAdapter", this.cp.getConfigurationValue("DSAdapter"));
            nameVsValue.put("StartDBServer", this.cp.getConfigurationValue("StartDBServer"));
            PersistenceConfigChanges persConfChangeObj = new PersistenceConfigChanges();
            persConfChangeObj.setConfNameVsValue(nameVsValue);
            persConfChangeObj.setConfNameVsProps(new HashMap());
            persConfChangeObj.setConfNameVsList(new HashMap());
            persConfChangeObj.setConfigToBeReplaced(new ArrayList());
            persConfChangeObj.setExtendedConfigXml(customerConfig);
            if (this.configChangeListener == null) {
               this.configChangeListener = (ConfigChangeListener)Thread.currentThread().getContextClassLoader().loadClass(listenerClass).newInstance();
            }

            if (this.configChangeListener.handlePersConfChanges(persConfChangeObj)) {
               ConfigurationParser.writeExtendedPersistenceConfFile(
                  persConfChangeObj.getConfNameVsValue(),
                  persConfChangeObj.getConfNameVsProps(),
                  persConfChangeObj.getConfNameVsList(),
                  persConfChangeObj.getConfigToBeReplaced()
               );
            }
         }
      }
   }

   @Override
   public void revertDBParamsChanges(String backUpDir) throws Exception {
      File oldDBParamsCheckFile = new File(backUpDir + File.separator + "conf" + File.separator + "olddbparams.handled");
      if (oldDBParamsCheckFile.exists()) {
         logger.log(Level.INFO, "Old DB params check file exists hence restoring the old DB params file from backup");
         this.copyFile(
            backUpDir + File.separator + "conf" + File.separator + "database_params.conf",
            server_home + File.separator + "conf" + File.separator + "database_params.conf"
         );
         oldDBParamsCheckFile.delete();
      }

      String[] dbs = new String[]{"mysql", "mssql", "postgres", "firebird"};

      for (int i = 0; i < dbs.length; i++) {
         String dbName = dbs[i];
         File dbParamsBackup = new File(backUpDir + File.separator + "conf" + File.separator + dbName + "_database_params.conf");
         if (dbParamsBackup.exists()) {
            logger.log(Level.INFO, "{0}_database_params.conf backup file exists, restoring it", dbName);
            File restoredFile = new File(server_home + File.separator + "conf" + File.separator + dbName + "_database_params.conf");
            restoredFile.delete();
            this.copyFile(dbParamsBackup.getCanonicalPath(), restoredFile.getCanonicalPath());
            dbParamsBackup.delete();
            if (restoredFile.exists()) {
               logger.log(Level.INFO, "{0}_database_params.conf file restored successfully", dbName);
            }
         }
      }
   }

   @Override
   public void revertPersistenceConfChanges(String backUpDir) {
      File customerConfigHandleFile = new File(backUpDir + File.separator + "conf" + File.separator + "customerconfig.handled");
      if (customerConfigHandleFile.exists()) {
         logger.log(Level.INFO, "Customer config check file exists hence deleting customer config xml file");
         File customerConfig = new File(System.getProperty("customer.config"));
         customerConfig.delete();
      }
   }

   protected Properties getMergedDBProps(DBParamsChanges dbPropsChangeObject, DBAdapter dbAdapter) throws FileNotFoundException, IOException {
      boolean overwrite = dbPropsChangeObject.getPropsChangePreference();
      logger.log(Level.INFO, "DB params overwrite property set to {0}", overwrite);
      File oldFile = dbPropsChangeObject.getProductOldFile();
      File newFile = dbPropsChangeObject.getProductNewFile();
      File customerFile = dbPropsChangeObject.getCustomerFile();
      Properties oldProps = new Properties();
      Properties newProps = new Properties();
      oldProps.load(new FileInputStream(oldFile));
      newProps.load(new FileInputStream(newFile));
      Properties customerProps = new Properties();
      customerProps.load(new FileInputStream(customerFile));
      Properties mergedProps = new Properties();
      mergedProps.putAll(customerProps);
      String driverName = "drivername";
      if (!oldProps.get(driverName).equals(customerProps.get(driverName))) {
         throw new UnsupportedOperationException("Drivername in the customer setup is different, hence PPM cannot be applied.");
      } else {
         oldProps.remove(driverName);
         newProps.remove(driverName);

         for (Map diff : this.getPropsDiff(oldProps, (Properties)newProps.clone())) {
            String key = (String)diff.get("key");
            if (key.equals("url")) {
               Map customerUrlMap = dbAdapter.splitConnectionURL((String)customerProps.get("url"));
               Map productOldUrlMap = dbAdapter.splitConnectionURL(oldProps.getProperty("url"));
               Map productNewUrlMap = dbAdapter.splitConnectionURL(newProps.getProperty("url"));
               Properties productOldUrlProps = productOldUrlMap.get("urlProps") != null ? (Properties)productOldUrlMap.get("urlProps") : new Properties();
               Properties productNewUrlProps = productNewUrlMap.get("urlProps") != null ? (Properties)productNewUrlMap.get("urlProps") : new Properties();
               Properties customerUrlProps = customerUrlMap.get("urlProps") != null ? (Properties)customerUrlMap.get("urlProps") : new Properties();
               Properties mergedUrlProps = new Properties();
               mergedUrlProps.putAll(customerUrlProps);

               for (Map urlDiff : this.getPropsDiff(productOldUrlProps, (Properties)productNewUrlProps.clone())) {
                  this.mergeProps(urlDiff, customerUrlProps, mergedUrlProps, overwrite);
               }

               String url = (String)customerUrlMap.get("urlWithoutProps");
               StringBuilder urlBuilder = new StringBuilder();
               urlBuilder.append(url);
               Set s = mergedUrlProps.entrySet();
               Iterator setIterator = s.iterator();
               if (setIterator.hasNext()) {
                  urlBuilder.append(customerUrlMap.get("jdbcurl_props_separator"));
               }

               while (setIterator.hasNext()) {
                  Entry e = (Entry)setIterator.next();
                  String k = (String)e.getKey();
                  String v = (String)e.getValue();
                  urlBuilder.append(k + "=" + v);
                  if (setIterator.hasNext()) {
                     urlBuilder.append(customerUrlMap.get("url_props_delimiter"));
                  }
               }

               mergedProps.put(key, urlBuilder.toString());
            } else if (!key.equals("username") && !key.equals("password")) {
               this.mergeProps(diff, customerProps, mergedProps, overwrite);
            }
         }

         return mergedProps;
      }
   }

   protected DBAdapter getDBAdapter(String dbType, ConfigurationParser cp) {
      Properties props = cp.getConfigurationProps(dbType);
      String dbAdapterClass = props.getProperty("dbadapter");
      DBAdapter dbAdapter = null;

      try {
         dbAdapter = (DBAdapter)Thread.currentThread().getContextClassLoader().loadClass(dbAdapterClass).newInstance();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return dbAdapter;
   }

   private List getPropsDiff(Properties oldProps, Properties newProps) throws FileNotFoundException, IOException {
      List mergedPropsMap = new ArrayList();
      Set s = oldProps.entrySet();
      Iterator i = s.iterator();

      while (i.hasNext()) {
         Map diff = new HashMap();
         Entry e = (Entry)i.next();
         String key = (String)e.getKey();
         String oldValue = (String)e.getValue();
         if (newProps.containsKey(key) && !newProps.get(key).equals(oldValue)) {
            diff.put("key", key);
            diff.put("oldvalue", oldValue);
            diff.put("newvalue", newProps.get(key));
            diff.put("state", "modified");
            mergedPropsMap.add(diff);
         } else if (!newProps.containsKey(key)) {
            diff.put("key", key);
            diff.put("value", oldValue);
            diff.put("state", "removed");
            mergedPropsMap.add(diff);
         }

         newProps.remove(key);
      }

      if (newProps.size() > 0) {
         s = newProps.entrySet();
         i = s.iterator();

         while (i.hasNext()) {
            Map diff = new HashMap();
            Entry e = (Entry)i.next();
            String key = (String)e.getKey();
            String value = (String)e.getValue();
            diff.put("key", key);
            diff.put("value", value);
            diff.put("state", "added");
            mergedPropsMap.add(diff);
         }
      }

      return mergedPropsMap;
   }

   private void mergeProps(Map diff, Properties customerProps, Properties mergedProps, boolean overwrite) {
      String state = (String)diff.get("state");
      String key = (String)diff.get("key");
      if (!state.equals("added") || customerProps.containsKey(key) && (customerProps.get(key).equals(diff.get("value")) || !overwrite)) {
         if (!state.equals("removed") || (diff.get("value").equals(customerProps.get(key)) || !overwrite) && !diff.get("value").equals(customerProps.get(key))) {
            if (state.equals("modified")
               && (
                  !customerProps.containsKey(key) && overwrite
                     || diff.get("oldvalue").equals(customerProps.get(key))
                     || !diff.get("oldvalue").equals(customerProps.get(key)) && overwrite
               )) {
               mergedProps.put(key, diff.get("newvalue"));
            }
         } else {
            mergedProps.remove(key);
         }
      } else {
         mergedProps.put(key, diff.get("value"));
      }
   }

   private void writeDBParamsFile(File newFile, Properties props) throws Exception {
      logger.log(Level.INFO, "Writing params file {0} using merged properties", newFile.getAbsoluteFile());
      StringBuilder contents = new StringBuilder();
      FileReader fr = new FileReader(newFile);
      BufferedReader br = new BufferedReader(fr);
      String line = "";

      while ((line = br.readLine()) != null) {
         if (line.startsWith("#")) {
            contents.append(line + "\n");
         } else if (line.trim().length() > 0) {
            String[] arr = line.split("=");
            String name = arr[0];
            String value = arr.length == 2 ? arr[1] : "";
            if (props.containsKey(name) && props.getProperty(name).equals(value)) {
               contents.append(line + "\n\n");
               props.remove(name);
            } else if (props.containsKey(name) && !props.getProperty(name).equals(value)) {
               contents.append(name + "=" + props.getProperty(name) + "\n\n");
               props.remove(name);
            } else if (!props.containsKey(name)) {
               contents.append("#" + name + "=" + value + "\n\n");
            }
         }
      }

      if (props.size() > 0) {
         for (Entry e : props.entrySet()) {
            String name = (String)e.getKey();
            String value = (String)e.getValue();
            contents.append(name + "=" + value + "\n\n");
         }
      }

      newFile.delete();
      FileWriter fw = new FileWriter(newFile, false);

      try {
         fw.write(contents.toString());
      } finally {
         fw.flush();
         fw.close();
      }
   }

   private void copyFile(String oldPath, String newPath) throws Exception {
      logger.log(Level.INFO, "Copying contents from {0} into {1}", new String[]{oldPath, newPath});
      StringBuilder contents = new StringBuilder();
      File oldFile = new File(oldPath);
      FileReader fr = new FileReader(oldFile);
      BufferedReader br = new BufferedReader(fr);
      String line = "";

      while ((line = br.readLine()) != null) {
         contents.append(line + "\n");
      }

      File newFile = new File(newPath);
      File parentDir = newFile.getParentFile();
      if (!parentDir.exists()) {
         parentDir.mkdirs();
      }

      FileWriter fw = new FileWriter(newFile);

      try {
         fw.write(contents.toString());
         fw.flush();
         fw.close();
         if (newFile.createNewFile()) {
            logger.log(Level.INFO, "Contents copied successfully");
         }
      } finally {
         br.close();
         fr.close();
      }
   }
}
