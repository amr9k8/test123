package com.adventnet.db.adapter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.json.Do2JsonConverter;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.DefaultFileHandler;
import com.zoho.framework.utils.FileHandler;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;

public class BackupRestoreUtil {
   private static final Logger LOGGER = Logger.getLogger(BackupRestoreUtil.class.getName());

   public static String getDynamicColumnsInfoFileLocation(String backupFolder) throws IOException, JSONException, DataAccessException {
      String filePath = new File(backupFolder + File.separator + "dcinfo.json").getCanonicalPath();
      Criteria dynamicColumnsCriteria = new Criteria(Column.getColumn("ColumnDetails", "IS_DYNAMIC"), true, 0);
      Do2JsonConverter.serialize(DataAccess.get("ColumnDetails", dynamicColumnsCriteria), filePath);
      return filePath;
   }

   static void executeCommand(List<String> cmds, Properties envProps, String errorMsgToIgnore) throws BackupRestoreException {
      if (errorMsgToIgnore != null) {
         errorMsgToIgnore = errorMsgToIgnore.toLowerCase(Locale.ENGLISH);
      }

      Process process = null;

      try {
         ProcessBuilder processBuilder = new ProcessBuilder(cmds);
         Map<String, String> environment = processBuilder.environment();
         if (envProps != null) {
            Enumeration<Object> keys = envProps.keys();

            while (keys.hasMoreElements()) {
               String key = (String)keys.nextElement();
               environment.put(key, envProps.getProperty(key));
            }
         }

         process = processBuilder.start();

         try (BufferedReader inputStreamBuff = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line = null;

            while ((line = inputStreamBuff.readLine()) != null) {
               LOGGER.info(line);
            }
         }

         try (BufferedReader errStreamBuff = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
            String errStreamString = null;

            while ((errStreamString = errStreamBuff.readLine()) != null) {
               LOGGER.warning(errStreamString);
               errStreamString = errStreamString.toLowerCase(Locale.ENGLISH);
               if (errorMsgToIgnore != null && !errStreamString.contains(errorMsgToIgnore)) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND);
               }
            }
         }

         int waitFor = process.waitFor();
         int exitValue = process.exitValue();
         LOGGER.log(Level.INFO, "Wait For returns :: [{0}] Process exitValue :: [{1}]", new Object[]{waitFor, exitValue});
         if (exitValue != 0) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND);
         }
      } catch (Exception var49) {
         var49.printStackTrace();
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var49);
      } finally {
         if (process != null) {
            process.destroy();
         }
      }
   }

   static FileHandler getFileHandler() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      String fileHandlerClassName = Configuration.getString("file.handler", PersistenceInitializer.getConfigurationValue("filehandler"));
      FileHandler fileHandler = (FileHandler)(fileHandlerClassName == null
         ? new DefaultFileHandler()
         : (FileHandler)Thread.currentThread().getContextClassLoader().loadClass(fileHandlerClassName).newInstance());
      return fileHandler;
   }
}
