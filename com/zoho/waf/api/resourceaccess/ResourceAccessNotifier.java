package com.zoho.waf.api.resourceaccess;

import com.zoho.waf.agent.WAFAgentPeriodicScheduleTask;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ResourceAccessNotifier extends WAFAgentPeriodicScheduleTask {
   private static final Logger LOGGER = Logger.getLogger(ResourceAccessNotifier.class.getName());
   private long lastNotifiedTime = -1L;
   private WAFAgentProxy agentProxy;
   private WAFApp wafApp;

   public ResourceAccessNotifier(String name, long scheduleTime, WAFAgentProxy agentProxy, WAFApp app) {
      super(name, scheduleTime);
      this.agentProxy = agentProxy;
      this.wafApp = app;
   }

   public WAFAgentProxy getWAFAgentProxy() {
      return this.agentProxy;
   }

   public WAFApp getWAFApp() {
      return this.wafApp;
   }

   @Override
   public void process() {
      try {
         WAFApp app = this.getWAFAgentProxy().getWAFApp();
         WAFAppAPIConfiguration apiConfiguration = app.getAppAPIConfiguration();
         JSONArray appAPIResourcceAccesses = new JSONArray();

         for (WAFAppAPIConfiguration config : apiConfiguration.getProtocolConfiguration().values()) {
            for (WAFAppAPI appAPI : config.getConfigurations()) {
               if (appAPI.isResourceAccessDiscoveryEnabled()) {
                  JSONObject appAPIObj = this.getAppAPIResourceAccess(appAPI);
                  if (appAPIObj != null) {
                     appAPIResourcceAccesses.put(appAPIObj);
                  }
               }
            }
         }

         if (appAPIResourcceAccesses.length() > 0) {
            ResourceAccessSender resourceAccessSender = new ResourceAccessSender(this.getWAFAgentProxy(), this.getWAFApp(), appAPIResourcceAccesses);
            resourceAccessSender.send();
            this.lastNotifiedTime = System.currentTimeMillis();
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Resource Access send failed with exception: {0}", var9.getMessage());
      }
   }

   private JSONObject getAppAPIResourceAccess(WAFAppAPI appAPI) {
      JSONArray dbResourceAccessesArray = null;
      JSONArray diskFileResourceAccessesArray = null;
      JSONArray appAPIResourceAccessesArray = null;
      if (appAPI.getDBResourceAccesses() != null) {
         Collection<DBResourceAccess> dbResourceAccesses = appAPI.getDBResourceAccesses().clearAndGetStoredResourceAccesses(this.lastNotifiedTime);
         if (!dbResourceAccesses.isEmpty()) {
            dbResourceAccessesArray = this.toJSON(dbResourceAccesses);
         }
      }

      if (appAPI.getDiskFileResourceAccesses() != null) {
         Collection<DiskFileResourceAccess> diskFileResourceAccesses = appAPI.getDiskFileResourceAccesses()
            .clearAndGetStoredResourceAccesses(this.lastNotifiedTime);
         if (!diskFileResourceAccesses.isEmpty()) {
            diskFileResourceAccessesArray = this.toJSON(diskFileResourceAccesses);
         }
      }

      if (appAPI.getAppAPIResourceAccesses() != null) {
         Collection<AppAPIResourceAccess> appAPIResourceAccesses = appAPI.getAppAPIResourceAccesses().clearAndGetStoredResourceAccesses(this.lastNotifiedTime);
         if (!appAPIResourceAccesses.isEmpty()) {
            appAPIResourceAccessesArray = this.toJSON(appAPIResourceAccesses);
         }
      }

      if (dbResourceAccessesArray == null && diskFileResourceAccessesArray == null && appAPIResourceAccessesArray == null) {
         return null;
      } else {
         JSONObject appAPIObj = new JSONObject();
         if (appAPI.getAPIId() != -1L) {
            appAPIObj.put("APP_API_AUTO_ID", appAPI.getAPIId());
         } else {
            appAPIObj.put("PROTOCOL", appAPI.getProtocol().name());
            switch (appAPI.getProtocol()) {
               case HTTP:
                  WAFAppHttpAPI appHttpAPI = (WAFAppHttpAPI)appAPI;
                  appAPIObj.put("PATH", appHttpAPI.getPath());
                  appAPIObj.put("METHOD", appHttpAPI.getMethod());
            }
         }

         appAPIObj.put("DB_RESOURCE_ACCESS", dbResourceAccessesArray);
         appAPIObj.put("DISK_FILE_RESOURCE_ACCESS", diskFileResourceAccessesArray);
         appAPIObj.put("APP_API_RESOURCE_ACCESS", appAPIResourceAccessesArray);
         return appAPIObj;
      }
   }

   private JSONArray toJSON(Collection<? extends ResourceAccess<?, ?>> resourceAccessCollection) {
      JSONArray jsonArray = new JSONArray();

      for (ResourceAccess<?, ?> resourceAccesses : resourceAccessCollection) {
         jsonArray.put(resourceAccesses.getData(FormatFactory.JSON).getOriginal());
      }

      return jsonArray;
   }
}
