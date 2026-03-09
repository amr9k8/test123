package com.manageengine.adssp.server.clustering;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPUtil;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.file.FileWatcher;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.json.JSONObject;

public class ClusterChangeListener implements MessageListener {
   public static final String LOGON_SCRIPT = "LOGON_SCRIPT";

   public void onMessage(Object o) {
      try {
         if (o != null) {
            List<String> joinedNodes = (List<String>)o;
            List<Address> addresses = new ArrayList<>();

            for (int i = 0; i < joinedNodes.size(); i++) {
               addresses.add(ClusterManager.getInstance().getAddress(joinedNodes.get(i)));
            }

            applyLicenseInCluster();
            updateSAMLCertificatesInCluster(addresses);
            IOSProfileConfigHandler.updateCertsInCluster(addresses);
            mirrorSTEAttachments(addresses);
            copyLogonScriptToCluster(addresses);
            this.copyI18nResourceToCluster(addresses);
            FileWatcher.copyFiles(joinedNodes);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   private void updateSDKConfigFilesInCluster() {
      File dir = new File(System.getProperty("server.dir") + File.separator + "bin" + File.separator + "rsa" + File.separator + "sdk" + File.separator);
      File[] directoryListing = dir.listFiles();
      if (ClusterUtil.isClusteringEnabledAndActive()) {
         try {
            if (directoryListing != null) {
               ClusterManager.getInstance().lock("UPDATE_SDKCONFIG");
               HashMap<String, Object> data = ClusterUtil.constructData("UPDATE_FILES");
               HashMap<String, byte[]> files = new HashMap<>();

               for (File child : directoryListing) {
                  String path = child.getAbsolutePath();
                  byte[] rsaAPIPropsBytes = FileUtil.getFileContentAsBytes(path, FileUtil.WHITE_LISTED_FILE_PATHS.RSA_SDK);
                  files.put(path, rsaAPIPropsBytes);
               }

               data.put("FILES", files);
               ClusterManager.getInstance().sendMessage(data, (List)null, -1L);
            }
         } catch (Exception var14) {
            Logger.getLogger("serverout").log(Level.SEVERE, "Error while locking cluster", (Throwable)var14);
         } finally {
            ClusterManager.getInstance().unlock("UPDATE_SDKCONFIG");
         }
      }
   }

   private void updateConnector() {
      if (ClusterUtil.isClusteringEnabled()) {
         try {
            JSONObject props = AccessURLHandler.getAccessURLProperties();
            if (props != null) {
               AccessURLHandler.updateConnector(props.optString("PROTOCOL"), props.optString("SERVER_NAME", null), props.getInt("PORT_NO"));
            }
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }
   }

   private void copyI18nResourceToCluster(List<Address> addresses) {
      try {
         String sspResource = File.separator + "resources" + File.separator + "adssp";
         String adsResource = File.separator + "resources" + File.separator + "ads";
         File ssp = new File(System.getProperty("server.dir") + sspResource);
         File ads = new File(System.getProperty("server.dir") + adsResource);
         this.copyFiles(ssp, addresses);
         this.copyFiles(ads, addresses);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private void copyFiles(File dir, List<Address> addresses) {
      FileInputStream fis = null;

      try {
         byte[] bytes = null;
         File[] files = dir.listFiles();
         if (files != null && files.length > 0) {
            for (int i = 0; i < files.length; i++) {
               if (files[i].isFile()) {
                  String path = files[i].getAbsolutePath().replace(System.getProperty("server.dir") + File.separator, "");
                  if (FileWatcher.isModified(Paths.get(path))) {
                     fis = new FileInputStream(files[i]);
                     bytes = new byte[fis.available()];
                     fis.read(bytes);
                     fis.close();
                     HashMap<String, byte[]> file = new HashMap<>();
                     file.put(files[i].getAbsolutePath().replace(System.getProperty("server.dir"), ""), bytes);
                     HashMap<String, Object> data = ClusterUtil.constructData("UPDATE_FILES");
                     data.put("FILES", file);
                     ClusterManager.getInstance().sendMessage(data, addresses, -1L);
                     ClusterUtil.setFileLastModifiedTime(path, files[i].lastModified());
                  }
               } else if (files[i].isDirectory()) {
                  this.copyFiles(files[i], addresses);
               }
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{fis});
      }
   }

   public static void copyLogonScriptToCluster(List<Address> addresses) {
      String path = File.separator + "bin" + File.separator + "ADSelfService_Enroll.hta";
      FileInputStream fis = null;

      try {
         ClusterManager.getInstance().lock("LOGON_SCRIPT");
         fis = new FileInputStream(System.getProperty("server.dir") + path);
         byte[] bytes = new byte[fis.available()];
         fis.read(bytes);
         HashMap<String, byte[]> files = new HashMap<>();
         files.put(path, bytes);
         HashMap<String, Object> data = ClusterUtil.constructData("UPDATE_FILES");
         data.put("FILES", files);
         ClusterManager.getInstance().sendMessage(data, addresses, -1L);
      } catch (Exception var9) {
         Logger.getLogger("serverout").log(Level.INFO, "Inside copyLogonScriptToCluster exception occurred ::" + var9.getMessage());
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{fis});
         ClusterManager.getInstance().unlock("LOGON_SCRIPT");
      }
   }

   static void applyLicenseInCluster() {
      try {
         LicenseUtil.applyLicenseInClusterNodes(null, null);
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }

   static void updateSAMLCertificatesInCluster(List<Address> addresses) {
      try {
         ClusterManager.getInstance().lock("SAML_CERT_LOCK");
         SAMLIDPUtil.updateSAMLCertificatesInCluster(addresses);
      } catch (Exception var5) {
         var5.printStackTrace();
      } finally {
         ClusterManager.getInstance().unlock("SAML_CERT_LOCK");
      }
   }

   static void mirrorSTEAttachments(List<Address> addresses) {
      FileInputStream fis = null;

      try {
         ClusterManager.getInstance().lock("STE_ATT_LOCK");
         Criteria mailPathCrit = new Criteria(Column.getColumn("SSPSTEMailDetails", "MAIL_ATT_PATH"), null, 1);
         DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("SSPSTEMailDetails", mailPathCrit);
         Row r = obj.getRow("SSPSTEMailDetails");
         Iterator<Row> iterator = obj.getRows("SSPSTEMailDetails");

         while (iterator.hasNext()) {
            r = iterator.next();
            String path = (String)r.get("MAIL_ATT_PATH");
            path = File.separator + "webapps" + File.separator + "adssp" + File.separator + path;
            HashMap<String, Object> pathData = ClusterUtil.constructData("MIRROR_STE_ATTACHMENTS");
            pathData.put("FOLDER_PATH", path);
            ClusterManager.getInstance().sendMessage(pathData, addresses, -1L);
            File[] files = new File(System.getProperty("server.dir") + path).listFiles();

            for (int i = 0; files != null && i < files.length; i++) {
               fis = new FileInputStream(files[i]);
               byte[] bytes = new byte[fis.available()];
               fis.read(bytes);
               fis.close();
               HashMap<String, byte[]> filesMap = new HashMap<>();
               filesMap.put(path.replace("/", "//") + File.separator + files[i].getName(), bytes);
               HashMap<String, Object> data = ClusterUtil.constructData("UPDATE_FILES");
               data.put("FILES", filesMap);
               ClusterManager.getInstance().sendMessage(data, addresses, -1L);
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         ClusterManager.getInstance().unlock("STE_ATT_LOCK");
         CommonUtil.closeSilently(new AutoCloseable[]{fis});
      }
   }
}
