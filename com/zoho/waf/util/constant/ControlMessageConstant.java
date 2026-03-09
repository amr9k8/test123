package com.zoho.waf.util.constant;

public class ControlMessageConstant {
   public static enum ControlMessage {
      CLEAR_LOCAL_CACHE("CLEAR_LOCAL_CACHE"),
      SYNCED_DATA("SYNCED_DATA"),
      INSTANT_SYNC("INSTANT_SYNC");

      private String controlMessage;

      private ControlMessage(String string) {
         this.controlMessage = string;
      }

      // $VF: synthetic method
      private static ControlMessageConstant.ControlMessage[] $values() {
         return new ControlMessageConstant.ControlMessage[]{CLEAR_LOCAL_CACHE, SYNCED_DATA, INSTANT_SYNC};
      }
   }
}
