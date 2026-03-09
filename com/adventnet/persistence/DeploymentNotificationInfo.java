package com.adventnet.persistence;

import com.zoho.conf.Configuration;
import java.io.File;
import java.io.Serializable;
import java.net.URL;

public class DeploymentNotificationInfo implements Serializable {
   private static final long serialVersionUID = -171400911113420063L;
   public static final int PRECREATE = 1;
   public static final int POSTCREATE = 2;
   public static final int POSTSTART = 3;
   public static final int PRESTOP = 4;
   public static final int PREDESTROY = 5;
   public static final int POSTDESTROY = 6;
   public static final int SERVER_STARTUP = 7;
   public static final int SERVER_SHUTDOWN = 8;
   public static final int INSTALL = 9;
   public static final int DEPLOY = 10;
   public static final int UNINSTALL = 11;
   public static final int UNDEPLOY = 12;
   public static final int POPULATE = 13;
   public static final int PRE_APP_STARTUP = 14;
   public static final int POST_APP_STARTUP = 15;
   public static final int POPULATE_APPLICATION_DATA = 16;
   private String applicationName;
   private String moduleName;
   private String tierId;
   private String tierType = "BE";
   private URL url;
   private boolean isFailure;
   private boolean fullPath;

   public DeploymentNotificationInfo(String applicationName, String moduleName, URL url, boolean isFailure) {
      this.applicationName = applicationName;
      this.moduleName = moduleName;
      this.tierId = Configuration.getString("tier-id");
      this.url = url;
      this.isFailure = isFailure;
   }

   public DeploymentNotificationInfo(String applicationName, String moduleName, URL url, boolean isFailure, boolean fullPath) {
      this.applicationName = applicationName;
      this.moduleName = moduleName;
      this.tierId = Configuration.getString("tier-id");
      this.url = url;
      this.isFailure = isFailure;
      this.fullPath = fullPath;
   }

   public String getApplicationName() {
      return this.applicationName;
   }

   public String getModuleName() {
      return this.moduleName;
   }

   public String getTierId() {
      return this.tierId;
   }

   public String getTierType() {
      return this.tierType;
   }

   public URL getResource(String fileName) {
      if (this.url == null) {
         return null;
      } else if (this.fullPath) {
         return this.url;
      } else if (this.moduleName != null && this.moduleName.equals("DeploymentManager")) {
         return this.getClass().getClassLoader().getResource(fileName);
      } else {
         File f = new File(this.url.getFile());
         if (f.exists() && f.isFile()) {
            String urlPrefix = "jar:" + this.url + "!/";

            try {
               URL resourceURL = new URL(urlPrefix + fileName);
               resourceURL.openStream().close();
               return resourceURL;
            } catch (Exception var7) {
               return null;
            }
         } else if (f.isDirectory()) {
            String urlstr = this.url.toString();
            if (!urlstr.endsWith("/")) {
               urlstr = urlstr + "/";
            }

            urlstr = urlstr + fileName;

            try {
               URL resourceURL = new URL(urlstr);
               String fileString = resourceURL.getFile();
               File resourceFile = new File(fileString);
               return resourceFile.exists() ? resourceURL : null;
            } catch (Exception var8) {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   public boolean isFailureNotification() {
      return this.isFailure;
   }

   @Override
   public String toString() {
      return "Notification: application="
         + this.applicationName
         + " moduleName="
         + this.moduleName
         + " tierId="
         + this.tierId
         + " tierType="
         + this.tierType
         + " isFailure="
         + this.isFailure
         + " URL="
         + this.url;
   }
}
