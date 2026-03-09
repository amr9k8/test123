package com.manageengine.ads.fw.logforward;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.logging.logforwarder.LogForwardInterface;
import com.manageengine.ads.fw.onpremise.logging.logforwarder.SyslogForwardFileConfigHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.TimeZone;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogForwardHandler {
   static LogForwardHandler instance = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   TimeZone timeZone = null;
   HashMap<String, LogForwardInterface> logForwarderInstanceMap = new HashMap<>();
   HashMap<String, HashMap<String, String>> logForwarderConfigMap = new HashMap<>();

   public static LogForwardHandler getInstance() {
      if (instance == null) {
         instance = new LogForwardHandler();
         instance.init();
      }

      return instance;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public void setTimeZone(TimeZone zone) {
      this.timeZone = zone;
   }

   public HashMap getLogForwarderConfig(String name) {
      return this.logForwarderConfigMap.containsKey(name) ? this.logForwarderConfigMap.get(name) : null;
   }

   public JSONArray getAllConfigs() {
      JSONArray retval = new JSONArray();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSLogForwardConfig", (Criteria)null);
         Iterator iter = obj.getRows("ADSLogForwardConfig");

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            HashMap<String, String> map = new HashMap<>();
            map.put("HOST", row.get("HOST").toString());
            map.put("FORWARDER_CLASS", row.get("FORWARDER_CLASS").toString());
            map.put("FORWARDER_NAME", row.get("FORWARDER_NAME").toString());
            map.put("PORT", row.get("PORT").toString());
            map.put("CONFIG_ID", row.get("CONFIG_ID").toString());
            this.getParams(Long.parseLong(row.get("CONFIG_ID").toString()), map);
            map.put("TYPE", row.get("TYPE").toString());
            map.put("IS_ENABLED", row.get("IS_ENABLED").toString());
            if (row.get("IS_DEFAULT") != null) {
               map.put("IS_DEFAULT", row.get("IS_DEFAULT").toString());
            }

            retval.put(map);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "LogForwardHandler.getAllConfigs", (Throwable)var6);
      }

      return retval;
   }

   private LogForwardInterface createLogForwardInstance(HashMap config) {
      try {
         Class classobj = Class.forName((String)config.get("FORWARDER_CLASS"));
         return (LogForwardInterface)classobj.newInstance();
      } catch (Exception var4) {
         logger.log(Level.INFO, "LogForwardHandler.createLogForwardInstance", (Throwable)var4);
         return null;
      }
   }

   public LogForwardInterface getLogForwarderInstance(HashMap config) throws JSONException {
      return this.logForwarderInstanceMap.containsKey(config.get("FORWARDER_NAME")) ? this.logForwarderInstanceMap.get(config.get("FORWARDER_NAME")) : null;
   }

   public boolean removeSyslogConfig(Long id) {
      try {
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSLogForwardConfig", "CONFIG_ID"), id, 0));
         SyslogForwardFileConfigHandler.getInstance().removeConfig(id);
         this.init();
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
            ClusterUtil.reInitLogForwarderInCluster();
         }

         return true;
      } catch (Exception var3) {
         logger.log(Level.INFO, "LogForwardHandler.removeSyslogConfig", (Throwable)var3);
         return false;
      }
   }

   public List<String> getDefaultProfiles() {
      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSLogForwardConfig", new Criteria(Column.getColumn("ADSLogForwardConfig", "IS_DEFAULT"), true, 0));
         Iterator iter = obj.getRows("ADSLogForwardConfig");
         ArrayList<String> defaultList = new ArrayList<>();

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            defaultList.add(row.get("FORWARDER_NAME").toString());
         }

         return defaultList;
      } catch (Exception var5) {
         logger.log(Level.INFO, "LogForwardHandler.getDefaultProfiles", (Throwable)var5);
         return null;
      }
   }

   public void enableDisableProfiles(String[] profilearray, boolean action) {
      try {
         UpdateQuery upQ = new UpdateQueryImpl("ADSLogForwardConfig");
         Criteria c1 = new Criteria(Column.getColumn("ADSLogForwardConfig", "FORWARDER_NAME"), profilearray, 8);
         upQ.setUpdateColumn("IS_ENABLED", action);
         upQ.setCriteria(c1);
         Class aClass = Class.forName("com.adventnet.persistence.DataAccess");
         Method method = aClass.getMethod("update", UpdateQuery.class);
         method.invoke(null, upQ);

         for (int i = 0; i < profilearray.length; i++) {
            this.logForwarderConfigMap.get(profilearray[i]).put("IS_ENABLED", String.valueOf(action));
         }

         for (int i = 0; i < profilearray.length; i++) {
            HashMap profileMap = this.logForwarderConfigMap.get(profilearray[i]);
            if (Boolean.parseBoolean((String)profileMap.get("SAVE_AS_FILE"))) {
               String forwarderName = (String)profileMap.get("FORWARDER_NAME");
               Properties props = new Properties();
               this.convertHashMapToProps(profileMap, forwarderName, props);
               SyslogForwardFileConfigHandler.getInstance().updateConfiguration(props);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "LogForwardHandler.enableDisableProfiles", (Throwable)var11);
      }
   }

   public boolean isAnyProfileEnabled(String[] profilearray) {
      try {
         Criteria c1 = new Criteria(Column.getColumn("ADSLogForwardConfig", "FORWARDER_NAME"), profilearray, 8);
         Criteria c2 = new Criteria(Column.getColumn("ADSLogForwardConfig", "IS_ENABLED"), true, 0);
         Criteria c = c1.and(c2);
         DataObject obj = CommonUtil.getPersistence().get("ADSLogForwardConfig", c);
         Row r = obj.getRow("ADSLogForwardConfig");
         if (r != null) {
            return true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "LogForwardHandler.isProfilesEnabled", (Throwable)var7);
      }

      return false;
   }

   public void setLogForwarderProfile(JSONObject data) throws Exception {
      try {
         Row row = new Row("ADSLogForwardConfig");
         DataObject obj = new WritableDataObject();
         boolean isNew = true;
         if (data.has("CONFIG_ID")) {
            obj = CommonUtil.getPersistence()
               .get("ADSLogForwardConfig", new Criteria(Column.getColumn("ADSLogForwardConfig", "CONFIG_ID"), data.getLong("CONFIG_ID"), 0));
            row = obj.getRow("ADSLogForwardConfig");
            isNew = false;
         }

         DataAccess.generateValues(row);
         row.set("FORWARDER_NAME", data.optString("FORWARDER_NAME", null));
         row.set("FORWARDER_CLASS", data.optString("FORWARDER_CLASS", null));
         row.set("HOST", data.optString("HOST", null));
         row.set("PORT", data.getInt("PORT"));
         if (data.has("TYPE")) {
            row.set("TYPE", data.optString("TYPE", null));
         }

         boolean isEnabled = data.has("IS_ENABLED") ? data.getBoolean("IS_ENABLED") : true;
         if (data.has("IS_DEFAULT")) {
            row.set("IS_DEFAULT", data.getBoolean("IS_DEFAULT"));
         }

         JSONObject params = data.getJSONObject("PARAMS");
         if (isNew) {
            row.set("IS_ENABLED", isEnabled);
            obj.addRow(row);

            for (int i = 0; i < params.names().length(); i++) {
               Row param = new Row("ADSLogForwardConfigParams");
               param.set("CONFIG_ID", Long.parseLong(row.get("CONFIG_ID").toString()));
               param.set("PARAM_NAME", params.names().optString(i, null));
               param.set("PARAM_VALUE", params.optString(params.names().optString(i, null), null));
               obj.addRow(param);
            }

            CommonUtil.getPersistence().add(obj);
            data.put("CONFIG_ID", row.get("CONFIG_ID").toString());
         } else {
            if (data.has("IS_ENABLED")) {
               row.set("IS_ENABLED", isEnabled);
            }

            DataObject paramObj = CommonUtil.getPersistence()
               .get(
                  "ADSLogForwardConfigParams",
                  new Criteria(Column.getColumn("ADSLogForwardConfigParams", "CONFIG_ID"), Long.parseLong(row.get("CONFIG_ID").toString()), 0)
               );
            String authToken = null;
            if (data.optString("FORWARDER_NAME").equals("splunkForward")) {
               Row authTokenRow = paramObj.getRow(
                  "ADSLogForwardConfigParams", new Criteria(Column.getColumn("ADSLogForwardConfigParams", "PARAM_NAME"), "authenticationToken", 0)
               );
               authToken = (String)authTokenRow.get("PARAM_VALUE");
               if (!params.optString("authenticationToken").equals("")) {
                  authToken = params.optString("authenticationToken", null);
               }
            }

            paramObj.deleteRows(
               "ADSLogForwardConfigParams",
               new Criteria(Column.getColumn("ADSLogForwardConfigParams", "CONFIG_ID"), Long.parseLong(row.get("CONFIG_ID").toString()), 0)
            );

            for (int i = 0; i < params.names().length(); i++) {
               Row param = new Row("ADSLogForwardConfigParams");
               param.set("CONFIG_ID", Long.parseLong(row.get("CONFIG_ID").toString()));
               param.set("PARAM_NAME", params.names().optString(i, null));
               if (data.optString("FORWARDER_NAME").equals("splunkForward") && params.names().optString(i).equals("authenticationToken")) {
                  param.set("PARAM_VALUE", authToken);
               } else {
                  param.set("PARAM_VALUE", params.optString(params.names().optString(i, null), null));
               }

               paramObj.addRow(param);
            }

            obj.updateRow(row);
            CommonUtil.getPersistence().update(paramObj);
            CommonUtil.getPersistence().update(obj);
         }

         if (data.optBoolean("SAVE_AS_FILE")) {
            Properties props = new Properties();
            props.put("FORWARDERS", data.optString("FORWARDER_NAME") + ",");
            props.put(
               data.optString("FORWARDER_NAME") + "_LOGFORWARDER_WAIT_ON_SOCKET_ERROR",
               CommonUtil.getProductParamValue("LOGFORWARDER_WAIT_ON_SOCKET_ERROR", "true")
            );
            this.convertJSONObjectToProps(data, data.optString("FORWARDER_NAME"), props);
            SyslogForwardFileConfigHandler.getInstance().updateConfiguration(props);
         }

         this.init();
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
            ClusterUtil.reInitLogForwarderInCluster();
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "LogForwardHandler.setLogForwarderProfile", (Throwable)var11);
         throw var11;
      }
   }

   public void disableLogForwarderProfile(Long config_id) throws Exception {
      try {
         DataObject obj = CommonUtil.getPersistence()
            .get("ADSLogForwardConfig", new Criteria(Column.getColumn("ADSLogForwardConfig", "CONFIG_ID"), config_id, 0));
         if (!obj.isEmpty()) {
            Row row = obj.getRow("ADSLogForwardConfig");
            row.set("IS_ENABLED", false);
            obj.updateRow(row);
            CommonUtil.getPersistence().update(obj);
            this.init();
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "LogForwardHandler.disableLogForwarderProfile", (Throwable)var4);
         throw var4;
      }
   }

   public void setValidLogForwarderProfile(JSONObject data) throws Exception {
      try {
         boolean isEnabled = data.has("IS_ENABLED") ? data.getBoolean("IS_ENABLED") : true;
         boolean isDestinationReachable = true;
         JSONObject params = data.getJSONObject("PARAMS");
         if (isEnabled) {
            try {
               InetAddress ipAddress = InetAddress.getByName(data.optString("HOST", null));
               if (!params.optString("protocol").equalsIgnoreCase("UDP")) {
                  int port = data.getInt("PORT");
                  new Socket(ipAddress, port);
               } else if (!ipAddress.isReachable(10000)) {
                  throw new Exception("HostNotFoundException");
               }
            } catch (Exception var8) {
               isDestinationReachable = false;
               logger.log(Level.INFO, "LogForwardHandler.setValidLogForwarderProfile", (Throwable)var8);
               throw new Exception("HostNotFoundException");
            }
         }

         if (isDestinationReachable) {
            this.setLogForwarderProfile(data);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "LogForwardHandler.setValidLogForwarderProfile", (Throwable)var9);
         throw var9;
      }
   }

   private synchronized void init() {
      try {
         this.logForwarderConfigMap = new HashMap<>();
         this.logForwarderInstanceMap = new HashMap<>();
         DataObject obj = CommonUtil.getPersistence().get("ADSLogForwardConfig", (Criteria)null);
         Iterator iter = obj.getRows("ADSLogForwardConfig");

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            HashMap<String, String> map = new HashMap<>();
            map.put("HOST", row.get("HOST").toString());
            map.put("FORWARDER_CLASS", row.get("FORWARDER_CLASS").toString());
            map.put("FORWARDER_NAME", row.get("FORWARDER_NAME").toString());
            map.put("PORT", row.get("PORT").toString());
            map.put("CONFIG_ID", row.get("CONFIG_ID").toString());
            this.getParams(Long.parseLong(row.get("CONFIG_ID").toString()), map);
            map.put("TYPE", row.get("TYPE").toString());
            map.put("IS_ENABLED", row.get("IS_ENABLED").toString());
            map.put("IS_DEFAULT", row.get("IS_DEFAULT").toString());
            map.put("LOGFORWARDER_WAIT_ON_SOCKET_ERROR", CommonUtil.getProductParamValue("LOGFORWARDER_WAIT_ON_SOCKET_ERROR", "true"));
            map.put("PRODUCT_NAME", CommonUtil.getProductTagName());
            this.logForwarderConfigMap.put(row.get("FORWARDER_NAME").toString(), map);
            this.logForwarderInstanceMap.put(row.get("FORWARDER_NAME").toString(), this.createLogForwardInstance(map));
         }

         SyslogForwardFileConfigHandler.getInstance().revokeInstance();
      } catch (Exception var5) {
         logger.log(Level.INFO, "LogForwardHandler.init", (Throwable)var5);
      }
   }

   public void getParams(long config_id, HashMap map) {
      try {
         DataObject obj = CommonUtil.getPersistence()
            .get("ADSLogForwardConfigParams", new Criteria(Column.getColumn("ADSLogForwardConfigParams", "CONFIG_ID"), config_id, 0));
         if (!obj.isEmpty()) {
            Iterator iter = obj.getRows("ADSLogForwardConfigParams");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               map.put(row.get("PARAM_NAME").toString(), row.get("PARAM_VALUE").toString());
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "LogForwardHandler.getParams", (Throwable)var7);
      }
   }

   public void reInitConfig() {
      try {
         instance = null;
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error while reinitializing config", (Throwable)var2);
      }
   }

   private void convertHashMapToProps(HashMap<String, String> config, String forwarderName, Properties props) {
      try {
         for (Entry<String, String> it : config.entrySet()) {
            String key = it.getKey();
            if (key.equals("CATEGORIES")) {
               JSONObject obj = new JSONObject(config.get(key));
               Iterator<String> objKeys = obj.keys();

               while (objKeys.hasNext()) {
                  String objKey = objKeys.next();
                  props.put(forwarderName + "_" + objKey, obj.get(objKey));
               }
            } else {
               props.put(forwarderName + "_" + key, config.get(key));
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "LogForwardHandler.convertHashMapToProps :", (Throwable)var10);
      }
   }

   private void convertJSONObjectToProps(JSONObject config, String forwarderName, Properties props) {
      try {
         Iterator<?> it = config.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            if (!key.equals("PARAMS") && !key.equals("CATEGORIES")) {
               props.put(forwarderName + "_" + key, config.optString(key));
            } else {
               JSONObject paramObj = config.optJSONObject(key);
               this.convertJSONObjectToProps(paramObj, forwarderName, props);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "LogForwardHandler.convertJSONObjectToProps :", (Throwable)var7);
      }
   }
}
