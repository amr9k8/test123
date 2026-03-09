package com.manageengine.ads.fw.common.response;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.HashMap;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class BaseStatusCode extends Exception implements Cloneable {
   private static final Logger LOGGER = Logger.getLogger(BaseStatusCode.class.getName());
   private long statusCode;
   private String displayText;
   private String displayTextKey;
   private String detailedMessage = null;
   private String tbShootingLink = null;
   private static final long serialVersionUID = 1L;
   private boolean isWindowsErrorCode = false;

   private BaseStatusCode(Long statusCodes) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSResponseStatusCodes", "STATUS_CODE"), statusCodes, 0);
         DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSResponseStatusCodes", criteria);
         if (!dataObject.isEmpty()) {
            Row firstRow = dataObject.getFirstRow("ADSResponseStatusCodes");
            String detailedMessage = (String)firstRow.get("DESCRIPTION");
            String displayText = (String)firstRow.get("DISPLAYTEXT");
            String bShootingLink = (String)firstRow.get("TROUBLESHOOTING_LINK");
            boolean isWindowsErrorCode = (Boolean)firstRow.get("IS_WINDOWS_ERROR_CODE");
            this.loadStatusMessage(statusCodes, displayText, detailedMessage, bShootingLink, isWindowsErrorCode);
         } else {
            this.loadStatusMessage(65535L, "ads.errorcode.displaytext.undefined", "Undefined Error", "", false);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while loading status code - {0}", (Throwable)var9);
         this.loadStatusMessage(65535L, "ads.errorcode.displaytext.undefined", "Undefined Error", "", false);
      }
   }

   private BaseStatusCode(Long statusCodes, String displayText) {
      this(statusCodes, displayText, displayText);
   }

   private BaseStatusCode(Long statusCodes, String displayText, String statusMsg) {
      this(statusCodes, displayText, statusMsg, null);
   }

   private BaseStatusCode(Long statusCodes, String displayText, String statusMsg, String tbShootingLink) {
      this.loadStatusMessage(statusCodes, displayText, statusMsg, tbShootingLink, false);
   }

   private void loadStatusMessage(Long statusCodes, String displayText, String statusMsg, String tbShootingLink, boolean isWindowsErrorCode) {
      this.statusCode = statusCodes;
      this.detailedMessage = statusMsg;
      this.displayText = displayText;
      this.displayTextKey = displayText;
      this.tbShootingLink = tbShootingLink;
      this.isWindowsErrorCode = isWindowsErrorCode;
   }

   public static BaseStatusCode getBaseStatusCode() {
      return getBaseStatusCode(65535L);
   }

   public static BaseStatusCode getBaseStatusCode(int statusCodes) {
      return getBaseStatusCode((long)statusCodes);
   }

   public static BaseStatusCode getBaseStatusCode(Long statusCodes) {
      BaseStatusCode code = collectFromCache(statusCodes);
      if (code == null) {
         code = new BaseStatusCode(statusCodes);
         addCache(statusCodes, code);
      }

      return code;
   }

   public static BaseStatusCode getBaseStatusCode(int statusCodes, String displayText) {
      return getBaseStatusCode((long)statusCodes, displayText);
   }

   public static BaseStatusCode getBaseStatusCode(Long statusCodes, String displayText) {
      BaseStatusCode code = getBaseStatusCode(statusCodes);

      try {
         code = code.clone();
         code.setDisplayText(displayText);
      } catch (Exception var4) {
         code = new BaseStatusCode(statusCodes, displayText);
      }

      return code;
   }

   public static BaseStatusCode getBaseStatusCode(int statusCodes, String displayText, String statusMsg) {
      return getBaseStatusCode((long)statusCodes, displayText, statusMsg);
   }

   public static BaseStatusCode getBaseStatusCode(Long statusCodes, String displayText, String statusMsg) {
      BaseStatusCode code = collectFromCache(statusCodes);
      if (code != null) {
         try {
            code = code.clone();
            code.setDisplayText(displayText);
            code.setMessage(statusMsg);
         } catch (Exception var5) {
            code = new BaseStatusCode(statusCodes, displayText, statusMsg);
         }

         return code;
      } else {
         code = new BaseStatusCode(statusCodes, displayText, statusMsg);
         addCache(statusCodes, code);
         return code;
      }
   }

   public static BaseStatusCode getBaseStatusCode(int statusCodes, String displayText, String statusMsg, String trblShootingLink) {
      return getBaseStatusCode((long)statusCodes, displayText, statusMsg, trblShootingLink);
   }

   public static BaseStatusCode getBaseStatusCode(Long statusCodes, String displayText, String statusMsg, String trblShootingLink) {
      BaseStatusCode code = collectFromCache(statusCodes);
      if (code != null) {
         try {
            code = code.clone();
            code.setDisplayText(displayText);
            code.setMessage(statusMsg);
            code.setTbShootingLink(statusMsg);
         } catch (Exception var6) {
            code = new BaseStatusCode(statusCodes, displayText, statusMsg, trblShootingLink);
         }

         return code;
      } else {
         code = new BaseStatusCode(statusCodes, displayText, statusMsg, trblShootingLink);
         addCache(statusCodes, code);
         return code;
      }
   }

   private static BaseStatusCode collectFromCache(Long statusCode) throws NullPointerException {
      if (statusCode != null) {
         HashMap<Long, BaseStatusCode> statusMap = (HashMap<Long, BaseStatusCode>)CacheHandler.get("ADSSTATUSCODECACHE");
         if (statusMap != null) {
            BaseStatusCode statuscache = statusMap.get(statusCode);
            if (statuscache != null) {
               return statuscache;
            }
         }
      }

      return null;
   }

   private static void addCache(Long statusCode, BaseStatusCode code) {
      if (code != null && statusCode != null) {
         HashMap<Long, BaseStatusCode> statusMap = (HashMap<Long, BaseStatusCode>)CacheHandler.get("ADSSTATUSCODECACHE");
         if (statusMap == null) {
            statusMap = new HashMap<>();
         }

         statusMap.put(statusCode, code);
         CacheHandler.put("ADSSTATUSCODECACHE", statusMap);
      }
   }

   private void setTbShootingLink(String tbShootingLink) {
      this.tbShootingLink = tbShootingLink;
   }

   private void setDisplayText(String displayText) {
      this.displayText = displayText;
      this.displayTextKey = displayText;
   }

   private void setMessage(String message) {
      this.detailedMessage = message;
   }

   public String getTbShootingLink() {
      return this.tbShootingLink;
   }

   public String getDisplayText() throws NullPointerException {
      if (this.displayText == null) {
         throw new NullPointerException();
      } else {
         return this.displayText;
      }
   }

   public String getStatusCode() {
      return this.isWindowsErrorCode ? String.valueOf(this.statusCode) : Long.toHexString(this.statusCode);
   }

   public long getOrgStatusCode() {
      return this.statusCode;
   }

   @Override
   public String getMessage() {
      return this.detailedMessage;
   }

   public BaseStatusCode resolveDisplayText(Locale locale) {
      try {
         this.displayText = I18N.getInstance().getBundle(locale).getString(this.displayTextKey);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while resolving display test", (Throwable)var3);
      }

      return this;
   }

   public BaseStatusCode clone() throws CloneNotSupportedException {
      return (BaseStatusCode)super.clone();
   }

   @Override
   public String toString() {
      return "Status Code 0x" + this.getStatusCode() + ": " + this.getMessage();
   }

   public String getDisplayTextKey() {
      return this.displayTextKey;
   }

   public static JSONObject getStatusJsonResponse(boolean flag, BaseStatusCode statusCode, Locale locale) throws JSONException {
      JSONObject responeObject = new JSONObject();
      responeObject.put("STATUS_FLAG", flag);
      responeObject.put("STATUS_CODE", Long.parseLong(statusCode.getStatusCode(), 16));
      responeObject.put("STATUS_MESSAGE", statusCode.resolveDisplayText(locale).getDisplayText());
      return responeObject;
   }

   public JSONObject getErrorJson(Locale locale) {
      JSONObject exJson = new JSONObject();
      JSONUtil.safePut(exJson, "STATUS_MESSAGE", this.resolveDisplayText(locale).getDisplayText());
      JSONUtil.safePut(exJson, "ERROR_CODE", this.getOrgStatusCode());
      JSONUtil.safePut(exJson, "SEVERITY", "SEVERE");
      JSONUtil.safePut(exJson, "I18N_RESOLVED", true);
      return exJson;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object clone() throws CloneNotSupportedException {
      return this.clone();
   }
}
