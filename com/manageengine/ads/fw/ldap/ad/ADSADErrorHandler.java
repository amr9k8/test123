package com.manageengine.ads.fw.ldap.ad;

import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSADErrorHandler {
   private Hashtable errors = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public Hashtable getErrors() {
      return this.errors;
   }

   public Hashtable getError(Object key) {
      logger.log(Level.INFO, "The key on error is : " + StringUtil.maskExceptFirstAndLast(String.valueOf(key)) + " t error e" + this.getErrorMessage(key));
      if (this.errors != null) {
         ArrayList<Hashtable> errorList = (ArrayList<Hashtable>)this.errors.get(key);
         return errorList != null ? errorList.get(0) : null;
      } else {
         return null;
      }
   }

   public String getSeverityLevel(Object key) {
      String s = null;
      if (this.errors != null) {
         ArrayList<Hashtable> errorList = (ArrayList<Hashtable>)this.errors.get(key);
         if (errorList != null && !errorList.isEmpty()) {
            Hashtable h = errorList.get(0);
            s = (String)h.get("ERROR_SEVERITY");
         }
      }

      return s;
   }

   public void checkForException(Object key) throws Exception {
      if (this.errors != null) {
         logger.log(Level.INFO, "ADS Error:" + StringUtil.maskExceptFirstAndLast(String.valueOf(key)));
         ArrayList<Hashtable> errorList = (ArrayList<Hashtable>)this.errors.get(key);
         if (errorList != null && !errorList.isEmpty()) {
            Hashtable h = errorList.get(0);
            String severity = (String)h.get("ERROR_SEVERITY");
            if ("SEVERE".equalsIgnoreCase(severity)) {
               String code = (String)h.get("ERROR_CODE");
               String message = (String)h.get("ERROR_MESSAGE");
               logger.log(Level.INFO, "Throwing ADS Exception : " + message + "::::: For the Key :::" + StringUtil.maskExceptFirstAndLast(String.valueOf(key)));
               throw new ADSADException(severity, code, message, key);
            }
         }
      }
   }

   public ArrayList getErrorMessage(Object key) {
      ArrayList throwList = new ArrayList();
      if (this.errors != null) {
         ArrayList<Hashtable> errorList = (ArrayList<Hashtable>)this.errors.get(key);
         new StringBuilder();
         if (errorList != null && !errorList.isEmpty()) {
            for (Hashtable hashtable : errorList) {
               throwList.add((String)hashtable.get("ERROR_MESSAGE"));
               if (hashtable.get("NATIVE_ERROR_MESSAGE") != null) {
                  throwList.add((String)hashtable.get("NATIVE_ERROR_MESSAGE"));
               }

               if (hashtable.get("ERROR_CODE") != null) {
                  throwList.add(" - ");
                  throwList.add("adssp.error.native.error_code");
                  throwList.add(" : ");
                  throwList.add((String)hashtable.get("ERROR_CODE"));
                  throwList.add("&&");
               }
            }
         }
      }

      return throwList;
   }

   public ArrayList<Hashtable> getErrorList(Object key) {
      ArrayList<Hashtable> errorList = new ArrayList<>();
      if (this.errors != null) {
         errorList = (ArrayList<Hashtable>)this.errors.get(key);
      }

      return errorList;
   }

   public void setErrorList(Object key, String errorSeverity, Object errorCode, Object errorMessage, Object nativeErrorMessage) {
      if (this.errors == null) {
         this.errors = new Hashtable();
      }

      ArrayList<Hashtable> errorList = (ArrayList<Hashtable>)this.errors.get(key);
      if (errorList == null) {
         errorList = new ArrayList<>();
      }

      Hashtable errorTable = new Hashtable();
      errorTable.put("ERROR_SEVERITY", errorSeverity);
      if (errorCode != null) {
         errorTable.put("ERROR_CODE", errorCode);
      }

      logger.log(Level.INFO, "setErrorList errorMessage : " + errorMessage);
      String frerr = null;
      if (errorMessage != null) {
         frerr = this.findReasonableErrorMessage((String)errorCode, errorMessage);
         logger.log(Level.INFO, " findReason Error Message " + errorMessage);
         errorTable.put("ERROR_MESSAGE", frerr);
      } else if (nativeErrorMessage != null) {
         frerr = this.findReasonableErrorMessage((String)errorCode, nativeErrorMessage);
         logger.log(Level.INFO, " findReason Error Message(nativeErrorMessage) " + errorMessage);
         errorTable.put("ERROR_MESSAGE", frerr);
      } else {
         errorTable.put("ERROR_MESSAGE", (String)errorMessage);
      }

      errorList.add(errorTable);
      logger.log(Level.INFO, "setting error lists : " + errorTable + " for the key : " + StringUtil.maskExceptFirstAndLast(String.valueOf(key)));
      this.errors.put(key, errorList);
   }

   public String findReasonableErrorMessage(String errorCode, Object errorMessage) {
      return (String)errorMessage;
   }

   @Override
   public String toString() {
      StringBuilder builder = new StringBuilder();
      if (this.errors == null) {
         return "Error Object is  null";
      } else {
         Enumeration enumeration = this.errors.keys();

         while (enumeration.hasMoreElements()) {
            String key = (String)enumeration.nextElement();
            ArrayList<Hashtable> list = (ArrayList<Hashtable>)this.errors.get(key);
            builder.append("key is " + StringUtil.maskExceptFirstAndLast(String.valueOf(key)));
            builder.append("error values = ");
            if (list != null && !list.isEmpty()) {
               for (Hashtable hashtable : list) {
                  builder.append("{");
                  builder.append("ERROR_SEVERITY : " + hashtable.get("ERROR_SEVERITY"));
                  builder.append("ERROR_CODE : " + hashtable.get("ERROR_CODE"));
                  builder.append("ERROR_MESSAGE : " + hashtable.get("ERROR_MESSAGE"));
                  builder.append("}, ");
               }
            }
         }

         return builder.toString();
      }
   }
}
