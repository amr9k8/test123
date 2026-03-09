package com.adventnet.sym.adsm.common.server.sms;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SMSErrorHandler {
   public static final String UNKNOWN_HOST_EXCEPTION = "401";
   public static final String UNEXPECTED_ERROR = "402";
   public static final String SMS_PENDING = "00000003";
   public static final int UNICODE_CHAR_LIMIT = 63;
   public static Logger logger = Logger.getLogger(SMSErrorHandler.class.getName());

   public static JSONObject getServerResponse(String error, String type) {
      JSONObject serverResponse = new JSONObject();

      try {
         if (error.equalsIgnoreCase("adssp.common.text.smssent")) {
            serverResponse.put("isResponseFailure", false);
            serverResponse.put("isTroubleShooingExists", false);
            serverResponse.put("responseMsg", error);
            return serverResponse;
         }

         setTrobleShootingSteps(error, serverResponse, type);
         serverResponse.put("isResponseFailure", true);
         serverResponse.put("isTroubleShooingExists", false);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return serverResponse;
   }

   public static void setTrobleShootingSteps(String error, JSONObject serverResponse, String type) {
      new JSONArray();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         boolean hasErrorInDB = false;
         JSONArray troubleShootingsSteps = new JSONArray();
         Criteria crit = new Criteria(Column.getColumn("SSPErrorCodeDetails", "SERVER_ERROR_CODE"), error, 2);
         crit = crit.and(new Criteria(Column.getColumn("SSPErrorCodeDetails", "PROVIDER_TYPE"), type, 2));
         DataObject dObj = DataAccess.get("SSPErrorCodeDetails", crit);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("SSPErrorCodeDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               hasErrorInDB = true;
               String errorDes = (String)r.get("ERROR_DESCRIPTION");
               if (!serverResponse.has("responseMsg")) {
                  serverResponse.put("responseMsg", errorDes);
               }

               String providerType = (String)r.get("PROVIDER_TYPE");
               JSONObject errorJSON = new JSONObject();
               errorJSON.put("tBHeader", providerType);
               errorJSON.put("tBHeaderMsg", (String)r.get("SERVER_ERROR_MESSAGE"));
               errorJSON.put("tBMsg", errorDes);
               JSONArray tbSteps = new JSONArray();
               String sspErrorCode = (String)r.get("SSP_ERROR_CODE");
               SelectQuery query = new SelectQueryImpl(Table.getTable("SSPErrorTrobleshootingStep"));
               query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"));
               query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"));
               query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "TROUBLESHOOTING_STEP"));
               SortColumn sortCol = new SortColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"), true);
               query.addSortColumn(sortCol);
               Criteria errorCodeCrit = new Criteria(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"), sspErrorCode, 0, false);
               query.setCriteria(errorCodeCrit);
               DataObject obj = CommonUtil.getPersistence().get(query);
               if (!obj.isEmpty()) {
                  Iterator it1 = obj.getRows("SSPErrorTrobleshootingStep");

                  while (it1.hasNext()) {
                     Row r1 = (Row)it1.next();
                     String tb = (String)r1.get("TROUBLESHOOTING_STEP");
                     tbSteps.put(rb.getString(tb));
                  }
               } else {
                  tbSteps.put("Server Error Code : " + error);
               }

               errorJSON.put("tbSteps", tbSteps);
               troubleShootingsSteps.put(errorJSON);
            }
         }

         if (hasErrorInDB) {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("troubleShootingsSteps", troubleShootingsSteps);
         } else {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("responseMsg", rb.getString(error));
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   public static String getProviderName(String providerName, String accessParams) throws Exception {
      String type = "";
      String customSMSType = "";
      if (!"GSMModem".equalsIgnoreCase(providerName) && !"Modem".equalsIgnoreCase(providerName)) {
         try {
            customSMSType = new JSONObject(accessParams).optString("CUSTOM_SMS_TYPE", null);
         } catch (Exception var6) {
            customSMSType = accessParams;
         }

         if ("Clickatell".equalsIgnoreCase(providerName)) {
            return SMSErrorHandler.SMS_PROVIDERS.CLICKATELL.toString();
         } else if ("SMPP".equalsIgnoreCase(customSMSType) && "Custom".equalsIgnoreCase(providerName)) {
            return SMSErrorHandler.SMS_PROVIDERS.SMPP.toString();
         } else if ("HTTP".equalsIgnoreCase(customSMSType) && "Custom".equalsIgnoreCase(providerName)) {
            return SMSErrorHandler.SMS_PROVIDERS.HTTP.toString();
         } else {
            return "SMTP".equalsIgnoreCase(customSMSType) && "Custom".equalsIgnoreCase(providerName) ? SMSErrorHandler.SMS_PROVIDERS.SMTP.toString() : type;
         }
      } else {
         return SMSErrorHandler.SMS_PROVIDERS.GSMModem.toString();
      }
   }

   public static String getDescriptionFromErrorCode(String errorCode, String type) {
      String errorDescription = null;

      try {
         boolean hasErrorInDB = false;
         new JSONArray();
         Criteria crit = new Criteria(Column.getColumn("SSPErrorCodeDetails", "SERVER_ERROR_CODE"), errorCode, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPErrorCodeDetails", "PROVIDER_TYPE"), type, 0));
         DataObject dObj = DataAccess.get("SSPErrorCodeDetails", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SSPErrorCodeDetails");
            errorDescription = (String)r.get("ERROR_DESCRIPTION");
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return errorDescription;
   }

   class ERROR_TABLE {
      public static final String NAME = "SSPErrorCodeDetails";
      public static final String SSP_ERROR_CODE = "SSP_ERROR_CODE";
      public static final String SERVER_ERROR_CODE = "SERVER_ERROR_CODE";
      public static final String SERVER_ERROR_MESSAGE = "SERVER_ERROR_MESSAGE";
      public static final String NOTIFICATION_TYPE = "NOTIFICATION_TYPE";
      public static final String PROVIDER_TYPE = "PROVIDER_TYPE";
      public static final String ERROR_DESCRIPTION = "ERROR_DESCRIPTION";
   }

   static enum SMS_PROVIDERS {
      GSMModem,
      CLICKATELL,
      SMTP,
      HTTP,
      SMPP;
   }

   class TROUBLESHOOT_TABLE {
      public static final String NAME = "SSPErrorTrobleshootingStep";
      public static final String STEPS_ID = "STEPS_ID";
      public static final String ERROR_CODE = "ERROR_CODE";
      public static final String TROUBLESHOOTING_STEP = "TROUBLESHOOTING_STEP";
   }
}
