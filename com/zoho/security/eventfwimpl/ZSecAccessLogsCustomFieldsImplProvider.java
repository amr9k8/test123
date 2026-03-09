package com.zoho.security.eventfwimpl;

import com.adventnet.iam.security.InfoFields;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.security.eventfw.CalleeInfo;
import com.zoho.security.eventfw.logImpl.LogImplProvider;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ZSecAccessLogsCustomFieldsImplProvider extends LogImplProvider {
   public static final String LOG_CUSTOM_FIELDS = "_custom_fields";
   public static final Logger LOGGER = Logger.getLogger(ZSecAccessLogsCustomFieldsImplProvider.class.getName());

   public void doLog(Map<String, Object> eventObject, CalleeInfo calleeInfo) {
      super.debug(eventObject, calleeInfo);
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      if (request == null) {
         LOGGER.log(Level.WARNING, "Unable to Push RequestInfo - Current Request is Null");
      } else {
         boolean isLimitFields = "com.adventnet.iam.security.SecurityFilter".equalsIgnoreCase(calleeInfo.getMonitoringClassName());
         Map<Object, Object> cf_map = getLogCustomFieldMap(request);

         for (Object customFieldLogObj : eventObject.values()) {
            if (customFieldLogObj != null && customFieldLogObj instanceof Map) {
               Map<Object, Object> customFieldMap = (Map<Object, Object>)customFieldLogObj;
               fillAccessLogFields(isLimitFields, request, customFieldMap, cf_map);
            }
         }
      }
   }

   public static void doLog(HttpServletRequest request, Map<String, Object> requestInfo, Map<String, Object> responseInfo) {
      Map<Object, Object> cf_map = getLogCustomFieldMap(request);
      fillAccessLogFields(true, request, requestInfo, cf_map);
      fillAccessLogFields(true, request, responseInfo, cf_map);
   }

   private static Map<Object, Object> getLogCustomFieldMap(HttpServletRequest request) {
      Map<Object, Object> cf_map = (Map<Object, Object>)request.getAttribute("_custom_fields");
      if (cf_map == null) {
         cf_map = new HashMap<>();
         request.setAttribute("_custom_fields", cf_map);
      }

      return cf_map;
   }

   private static void fillAccessLogFields(boolean isLimitFields, HttpServletRequest request, Map<?, ?> customFieldMap, Map<Object, Object> cf_map) {
      if (isLimitFields) {
         for (InfoFields.ACCESSLOGFIELDS fields : InfoFields.ACCESSLOGFIELDS.values()) {
            String fieldValue = fields.getValue();
            if (customFieldMap.containsKey(fieldValue)) {
               cf_map.put(fields.getLogFieldValue(), customFieldMap.get(fieldValue));
            }
         }
      } else {
         cf_map.putAll((Map<? extends Object, ? extends Object>)customFieldMap);
      }
   }
}
