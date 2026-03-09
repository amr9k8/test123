package com.zoho.waf.agent.tip;

public class TIPAgentException extends Exception {
   private static final long serialVersionUID = 1L;

   public TIPAgentException(String message) {
      super(message);
   }

   public TIPAgentException(String message, Exception e) {
      super(message, e);
   }

   public static enum TIPAgentErrorCode {
      INDICATOR_NOT_READY("BINARY FILE OF INDICATOR NOT READY"),
      INVALID_IP_ADDRESS("INVALID_IP_ADDRESS"),
      FILE_NOT_INITIALISED("BINARY FILE NOT INITIALISED"),
      TIP_AGENT_NOT_INITIALISED("TIP AGENT NOT INITIALISED"),
      CONNECTION_REFUSED("Unable to make a connection with TIP server"),
      INVALID_INTEVRAL_PASSED("Interval value not within the specified limits");

      private final String message;

      private TIPAgentErrorCode(String string) {
         this.message = string;
      }

      public String getMessage() {
         return this.message;
      }

      // $VF: synthetic method
      private static TIPAgentException.TIPAgentErrorCode[] $values() {
         return new TIPAgentException.TIPAgentErrorCode[]{
            INDICATOR_NOT_READY, INVALID_IP_ADDRESS, FILE_NOT_INITIALISED, TIP_AGENT_NOT_INITIALISED, CONNECTION_REFUSED, INVALID_INTEVRAL_PASSED
         };
      }
   }
}
