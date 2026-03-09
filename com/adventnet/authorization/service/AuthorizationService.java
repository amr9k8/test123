package com.adventnet.authorization.service;

import com.adventnet.authentication.RoleCache;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authorization.AuthorizationEngine;
import com.adventnet.mfw.message.DataObjectFilter;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.xml.Xml2DoConverter;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthorizationService implements Service {
   private static Logger logger = Logger.getLogger(AuthorizationService.class.getName());
   private static String policyFileName = "auth-policy.xml";
   private static String authConfFileName = "auth-conf.xml";
   private static boolean fgaEnabled = false;
   private static boolean cgaEnabled = false;
   private String dataModelTopicName = "DataModelTopic";

   public void create(DataObject serviceDO) throws Exception {
      AuthorizationEngine.isLocal = true;
      if (serviceDO == null) {
         throw new Exception("Authorization Service not initialized as service dataobject is empty");
      } else {
         Iterator itr = serviceDO.getRows("ServiceProperties");
         Row temp = null;
         String fga = null;
         String cga = null;

         while (itr.hasNext()) {
            temp = (Row)itr.next();
            if (((String)temp.get("PROPERTY")).equals("FGA")) {
               fga = (String)temp.get("VALUE");
            }

            if (((String)temp.get("PROPERTY")).equals("CGA")) {
               cga = (String)temp.get("VALUE");
            }
         }

         fgaEnabled = Boolean.valueOf(fga);
         cgaEnabled = Boolean.valueOf(cga);
      }
   }

   public void start() throws Exception {
      AuthorizationEngine.updateTableCache("security", true);
      if (PersistenceInitializer.isColdStart()) {
      }

      AuthorizationEngine.setFGAEnabled(fgaEnabled);
      AuthorizationEngine.setCGAEnabled(cgaEnabled);
      AuthorizationEngine.addTableCacheForUnModelledModules();
   }

   public void stop() {
      logger.log(Level.FINEST, "authorizationService.stopService invoked");
   }

   public void destroy() throws Exception {
      AuthorizationEngine.setCGAEnabled(false);
      AuthorizationEngine.setFGAEnabled(false);
   }

   public void refresh() {
   }

   private void populateDefaultAuthConf(String module) throws Exception {
      try {
         String homeDir = System.getProperty("server.dir") + "/";
         logger.log(Level.FINEST, "home dir obtained is : {0}", homeDir);
         URL url = new URL(URLDecoder.decode(new File(homeDir + "conf/Authentication/" + authConfFileName).toURI().toURL().toExternalForm(), "UTF-8"));
         logger.log(Level.FINEST, "auth conf file url obtained is : {0}", url);
         if (url != null) {
            Row dao = null;
            AuthDBUtil.populateAuthConf(url, dao);
         }
      } catch (Exception var5) {
         logger.log(Level.FINEST, "Exception thrown while populating default configuration : {0}", (Throwable)var5);
         throw new RuntimeException(var5);
      }
   }

   private void populateDefaultAuthPolicy(String module) throws Exception {
      URL url = null;
      File file = new File(System.getProperty("server.dir") + "/conf/Authorization/" + policyFileName);
      if (file.exists()) {
         url = new URL(URLDecoder.decode(file.toURI().toURL().toExternalForm(), "UTF-8"));
         logger.log(Level.FINEST, "default authorization policy file url obtained is : {0}", url);
         if (url == null) {
            logger.log(Level.FINEST, "No authorization policy found, ignored");
            return;
         }

         this.populate(url, module);
      }
   }

   private Row getModuleRow(String moduleName) throws DataAccessException {
      if (moduleName == null) {
         return null;
      } else {
         Row confToModuleRow = new Row("ConfFileToAppln");
         confToModuleRow.set(2, moduleName);
         return confToModuleRow;
      }
   }

   private void populate(URL url, String module) throws Exception {
      try {
         DataObject urlDO = Xml2DoConverter.transform(url);
         logger.log(Level.FINEST, "Dataobject obtained from url : {0} is : {1}", new Object[]{url, urlDO});
         DataAccess.add(urlDO);
      } catch (DataAccessException var4) {
         logger.log(Level.SEVERE, "DataAccessException caught while trying to populate url : {0}", url);
         logger.log(Level.SEVERE, "Exception  : {0}", (Throwable)var4);
         throw new RuntimeException("DataAccessException occured while populating dataobject", var4);
      }
   }

   private void registerForRoleCaching() throws Exception {
      RoleCache.populateRoleCache();
      DataObjectFilter dof = new DataObjectFilter();
      List tblList = new ArrayList();
      tblList.add("AaaAuthorizedRole");
      tblList.add("AaaImpliedRole");
      dof.setTableList(tblList);
      Messenger.subscribe(this.dataModelTopicName, new AuthorizationService.DataModelNotificationListener(), true, dof);
   }

   public class DataModelNotificationListener implements MessageListener {
      public void onMessage(Object msgArg) {
         try {
            System.out.println("Notification received .......... ");
            RoleCache.populateRoleCache();
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }
   }
}
