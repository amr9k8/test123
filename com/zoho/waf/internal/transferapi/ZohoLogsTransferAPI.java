package com.zoho.waf.internal.transferapi;

import com.zoho.logs.logclient.v2.LogAPI;
import com.zoho.logs.logclient.v2.json.ZLList;
import com.zoho.logs.logclient.v2.json.ZLMap;
import com.zoho.logs.manager.agent.AgentConf;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPI;
import com.zoho.waf.core.event.transfer.error.EventTransferErrorCode;
import com.zoho.waf.core.event.transfer.error.EventTransferException;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ZohoLogsTransferAPI implements WAFOrgEventTransferAPI {
   private static final Logger LOGGER = Logger.getLogger(ZohoLogsTransferAPI.class.getName());
   public static final String NAME = "ZohoLogs";
   private static final String LOG_TYPE = "event";
   private static LogAPI logAPI = null;

   @Override
   public String getName() {
      return "ZohoLogs";
   }

   @Override
   public void doPush(WAFOrgEvent event) throws EventTransferException {
      if (logAPI != null) {
         try {
            Map<String, Object> eventObject = (Map<String, Object>)event.getData(FormatFactory.MAP).getOriginal();
            ZLMap eventDataMap = toZLMap(eventObject);
            LogAPI.log("event", eventDataMap);
         } catch (Exception var4) {
            LOGGER.log(Level.INFO, "Unable to push event into zohologs", (Throwable)var4);
            throw new EventTransferException(EventTransferErrorCode.EVENT_TRANSFER_FAILED, var4);
         }
      }
   }

   private static ZLMap toZLMap(Map<String, Object> eventObject) {
      ZLMap map = new ZLMap();

      for (Entry<String, Object> entry : eventObject.entrySet()) {
         String key = StringUtil.toLowerCase(entry.getKey());
         Object value = entry.getValue();
         if (value != null) {
            if (value instanceof Map) {
               map.put(key, toZLMap((Map<String, Object>)value));
            } else if (value instanceof JSONObject) {
               map.put(key, toZLMap(((JSONObject)value).toMap()));
            } else if (value instanceof Collection) {
               map.put(key, toZLList((Collection)value));
            } else if (value instanceof JSONArray) {
               map.put(key, toZLList((JSONArray)value));
            } else if (value instanceof Boolean) {
               map.put(key, (Boolean)value);
            } else if (value instanceof Integer) {
               map.put(key, (Integer)value);
            } else if (value instanceof Long) {
               map.put(key, (Long)value);
            } else if (value instanceof Float) {
               map.put(key, (Float)value);
            } else if (value instanceof Double) {
               map.put(key, (Double)value);
            } else if (value instanceof Object[]) {
               map.put(key, toZLList((Object[])value));
            } else {
               map.put(key, value.toString());
            }
         }
      }

      return map;
   }

   private static ZLList toZLList(Collection collection) {
      Iterator<Object> vIter = collection.iterator();
      ZLList list = null;

      while (vIter.hasNext()) {
         Object value = vIter.next();
         if (value != null) {
            value = toZLData(value);
            if (list == null) {
               list = new ZLList(value.getClass());
            }

            list.add(value);
         }
      }

      return list;
   }

   private static ZLList toZLList(JSONArray array) {
      Iterator<Object> vIter = array.iterator();
      ZLList list = null;

      while (vIter.hasNext()) {
         Object value = vIter.next();
         if (value != null) {
            value = toZLData(value);
            if (list == null) {
               list = new ZLList(value.getClass());
            }

            list.add(value);
         }
      }

      return list;
   }

   private static ZLList toZLList(Object[] array) {
      ZLList list = null;

      for (int i = 0; i < array.length; i++) {
         Object value = array[i];
         if (value != null) {
            value = toZLData(value);
            if (list == null) {
               list = new ZLList(value.getClass());
            }

            list.add(value);
         }
      }

      return list;
   }

   private static Object toZLData(Object data) {
      if (data instanceof Map) {
         return toZLMap((Map<String, Object>)data);
      } else if (data instanceof Collection) {
         return toZLList((Collection)data);
      } else if (data instanceof JSONObject) {
         return toZLMap(((JSONObject)data).toMap());
      } else if (data instanceof JSONArray) {
         return toZLList((JSONArray)data);
      } else {
         return !(data instanceof Boolean)
               && !(data instanceof Integer)
               && !(data instanceof Long)
               && !(data instanceof Float)
               && !(data instanceof Double)
               && !(data instanceof String)
               && !(data instanceof ZLMap)
               && !(data instanceof ZLList)
            ? data.toString()
            : data;
      }
   }

   static {
      try {
         AgentConf.globalConf.getServiceName();
         logAPI = new LogAPI();
      } catch (Exception var1) {
         LOGGER.log(Level.WARNING, "Exception occurred while initializing the LogAPI instance : {0}", var1.getMessage());
      } catch (Throwable var2) {
         LOGGER.log(Level.WARNING, "Exception occurred while initializing the servicename/LogAPI instance : {0}", var2.getMessage());
      }
   }
}
