package com.manageengine.adssp.server.exception;

import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ADSSPException extends RuntimeException {
   private static Logger logger = Logger.getLogger(ADSSPException.class.getName());
   private String detailMessage;
   private ArrayList msgList;
   private Object[] replaceArgument;
   private Hashtable hash;
   private String errorCode = null;
   public static final String DEMO_RESTRICTION = "DEMO_RESTRICTION";
   public static final String LICENSE_RESTRICTION = "LICENSE_RESTRICTION";
   public static final String INVALID_FILE_PATH = "INVALID_FILE_PATH";
   public static final String INVALID_CHECKSUM = "INVALID_CHECKSUM";

   public ADSSPException(Hashtable h) {
      this.hash = h;
   }

   public ADSSPException(String message) {
      this.detailMessage = message;
   }

   public ADSSPException(String message, String errorCode) {
      this.detailMessage = message;
      this.errorCode = errorCode;
   }

   public ADSSPException(String message, Object[] arg) {
      this.detailMessage = message;
      this.replaceArgument = arg;
   }

   public ADSSPException(ArrayList messageList) {
      this.msgList = messageList;
   }

   public Hashtable getMultipleException() {
      Hashtable h = new Hashtable();
      Enumeration e = this.hash.keys();

      while (e.hasMoreElements()) {
         String nextKey = (String)e.nextElement();
         Object nextVal = this.hash.get(nextKey);
         String value = "";
         if (nextVal instanceof NativeException) {
            NativeException ne = (NativeException)nextVal;
            value = ne.getExceptionMsg();
         } else {
            value = nextVal.toString();
         }

         h.put(nextKey, value);
      }

      logger.log(Level.INFO, "Returning List of Native Exception Pairs : " + h);
      return h;
   }

   @Override
   public String getMessage() {
      return this.detailMessage;
   }

   public String getMessage(HttpServletRequest request) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      return this.retErrorMsg(rb);
   }

   private String retErrorMsg(ADSSPResourceBundle rb) {
      StringBuilder strBuilder = new StringBuilder();
      if (this.msgList != null && !this.msgList.isEmpty()) {
         for (Object errorMsg : this.msgList) {
            strBuilder.append(rb.getString(errorMsg.toString()));
         }

         return strBuilder.toString();
      } else if (this.replaceArgument != null) {
         return MessageFormat.format(rb.getString(this.detailMessage), this.replaceArgument);
      } else {
         logger.log(Level.INFO, "ADSSP Exception occured :" + rb.getString(this.detailMessage));
         return rb.getString(this.detailMessage);
      }
   }

   public String getErrorCode() {
      return this.errorCode;
   }

   public void setErrorCode(String errorCode) {
      if (errorCode != null) {
         this.errorCode = errorCode;
      }
   }

   public String getURI(HttpServletRequest request) {
      String requestUri = (String)request.getAttribute("javax.servlet.error.request_uri");
      if (requestUri == null) {
         requestUri = "Unknown";
      }

      return requestUri;
   }
}
