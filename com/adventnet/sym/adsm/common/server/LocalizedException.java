package com.adventnet.sym.adsm.common.server;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import java.text.MessageFormat;
import java.util.ArrayList;
import javax.servlet.http.HttpServletRequest;

public class LocalizedException extends Exception {
   private String detailMessage;
   private ArrayList msgList;
   private Object[] replaceArgument;

   public LocalizedException(String message) {
      this.fillInStackTrace();
      System.out.println("The Message : " + message);
      this.detailMessage = message;
   }

   public LocalizedException(String message, Object[] arg) {
      this.fillInStackTrace();
      System.out.println("The Message object argu : " + message);
      this.detailMessage = message;
      this.replaceArgument = arg;
   }

   public LocalizedException(ArrayList messageList) {
      this.fillInStackTrace();
      System.out.println("The Message List : " + messageList);
      this.msgList = messageList;
   }

   public String getMessage(HttpServletRequest request) {
      System.out.println("in get message request .. ");
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      System.out.println("R B : " + rb + " == " + this.msgList);
      StringBuilder strBuilder = new StringBuilder();
      if (this.msgList != null && !this.msgList.isEmpty()) {
         for (Object errorMsg : this.msgList) {
            strBuilder.append(rb.getString(errorMsg.toString()));
         }

         return strBuilder.toString();
      } else {
         return this.replaceArgument != null ? MessageFormat.format(rb.getString(this.detailMessage), this.replaceArgument) : rb.getString(this.detailMessage);
      }
   }
}
