package com.manageengine.ads.fw.db.adapter;

import com.adventnet.db.adapter.postgres.PostgresDBAdapter;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;

public class ADSPostgresDBAdapter extends PostgresDBAdapter {
   Logger logger = Logger.getLogger("ADSLogger");

   protected List<String> getTableNamesForBackUp() {
      List<String> tableList = new ArrayList<>();
      List<String> excludedTableList = BackupDBUtil.getExcludedTableList();
      this.logger.log(Level.INFO, "PostgresDBAdapter : getTableNamesForBackUp method");

      try {
         for (Object tdObj : MetaDataUtil.getTableDefinitions()) {
            TableDefinition tDef = (TableDefinition)tdObj;
            if (!tDef.isTemplate()) {
               String tableName = tDef.getTableName();
               if (excludedTableList == null || excludedTableList != null && !excludedTableList.contains(tableName)) {
                  tableList.add(tDef.getTableName());
               }
            }
         }
      } catch (MetaDataException var7) {
         this.logger.log(Level.INFO, " ", (Throwable)var7);
      }

      this.logger.log(Level.INFO, "No of tables going to be backed up is : " + tableList.size());
      return tableList;
   }

   public void setUpDB(String connectionURL, String userName, String password) throws IOException {
      String dbHome = System.getProperty("db.home", System.getProperty("server.home") + File.separator + "pgsql");
      String pgctlPath = dbHome + File.separator + "bin" + File.separator + "pg_ctl.exe";

      try {
         super.setUpDB(connectionURL, userName, password);
      } catch (IOException var20) {
         IOException ex = var20;

         try {
            String message = null;
            String redirectionLink = null;
            if (System.getProperty("java.i18n.resource.system_baseName") != null) {
               ADSResourceBundle rb = I18N.getSystemInstance().getSystemBundle();
               redirectionLink = rb.getString("ads.system.startup_failed_url_link");
               message = rb.getString("ads.system.startup.check_antivirus_quarantined_this_file");
            } else {
               String baseName = System.getProperty("java.i18n.resource.baseName");
               Locale locale = I18NUtil.getDefaultLocale();
               ADSResourceBundle rb = I18N.getInstance().getBundle(baseName, locale);
               redirectionLink = rb.getString("ads.startup.startup_failed_url_link");
               message = rb.getString("ads.startup.startup_failed_antivirus_quarantined_this_file");
            }

            if (!redirectionLink.contains("?")) {
               redirectionLink = redirectionLink + "?build=" + CommonUtil.getBuildNumber() + "&errorCode=" + this.getErrorCode(ex);
            } else {
               redirectionLink = redirectionLink + "&build=" + CommonUtil.getBuildNumber() + "&errorCode=" + this.getErrorCode(ex);
            }

            String path = System.getProperty("server.home") + File.separator + "conf" + File.separator + "ZohoCreator.properties";
            FileInputStream fis = null;

            try {
               Properties props = new Properties();
               if (new File(path).exists()) {
                  fis = new FileInputStream(path);
                  props.load(fis);
               }

               if (props.containsKey("ID")) {
                  redirectionLink = redirectionLink + "&CID=" + props.getProperty("ID");
               }
            } catch (Exception var17) {
               this.logger.log(Level.INFO, "Exception While Reading Customer ID form zoho.properties file", (Throwable)var17);
            } finally {
               if (fis != null) {
                  fis.close();
               }
            }

            new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", redirectionLink).start();
            if (message.equalsIgnoreCase("ads.startup.startup_failed_antivirus_quarantined_this_file")
               || message.equalsIgnoreCase("ads.system.startup.check_antivirus_quarantined_this_file")) {
               message = "{0} file does not exist or is being used by some other program. Please check if your antivirus software has quarantined this file or close any other program that might be using it.";
            }

            String errorMessage = MessageFormat.format(message, pgctlPath);
            JOptionPane.showMessageDialog(null, errorMessage, "Information", 1);
         } catch (Exception var19) {
            this.logger.log(Level.INFO, " ", (Throwable)var19);
         }

         this.logger.log(Level.INFO, " ", (Throwable)var20);
         this.logger.log(Level.INFO, "Some Problem occurred in setting up the DB");
         throw new IOException(var20.getMessage());
      }
   }

   public String getErrorCode(Exception e) {
      String errCode = e.getMessage().toLowerCase();
      if (errCode.contains("since another instance of postgres is running")) {
         errCode = "PORT_USED_BY_POSTGRES";
      } else if (errCode.contains("trying to start postgressql server failed")) {
         errCode = "PORT_UNAVAILABLE";
      } else if (errCode.contains("is different from")) {
         errCode = "PORT_DIFFERS";
      } else if (errCode.contains("data directory is initialized")) {
         errCode = "NO_POSTGRESQL_CONF";
      } else if (errCode.contains("pg_isready file")) {
         errCode = "NO_PG_ISREADY_FILE";
      } else if (errCode.contains("specified file not found")) {
         errCode = "NO_DB_PARAMS_FILE";
      } else if (errCode.contains("problem while starting database")) {
         errCode = "ERROR_STARTING_DB";
      } else if (errCode.contains("hostname cannot be null")) {
         errCode = "HOSTNAME_UNAVAILABLE";
      } else if (errCode.contains("whether the antivirus software has quarantined the file")) {
         errCode = "NO_PG_CTL";
      } else if (errCode.contains("error occured while getting data directory owner name")) {
         errCode = "ERROR_GETTING_DATA_DIR_OWNER";
      }

      return errCode;
   }
}
