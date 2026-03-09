package javax.websocket;

public class CloseReason {
   private final CloseReason.CloseCode closeCode;
   private final String reasonPhrase;

   public CloseReason(CloseReason.CloseCode closeCode, String reasonPhrase) {
      this.closeCode = closeCode;
      this.reasonPhrase = reasonPhrase;
   }

   public CloseReason.CloseCode getCloseCode() {
      return this.closeCode;
   }

   public String getReasonPhrase() {
      return this.reasonPhrase;
   }

   @Override
   public String toString() {
      return "CloseReason: code [" + this.closeCode.getCode() + "], reason [" + this.reasonPhrase + "]";
   }

   public interface CloseCode {
      int getCode();
   }

   public static enum CloseCodes implements CloseReason.CloseCode {
      NORMAL_CLOSURE(1000),
      GOING_AWAY(1001),
      PROTOCOL_ERROR(1002),
      CANNOT_ACCEPT(1003),
      RESERVED(1004),
      NO_STATUS_CODE(1005),
      CLOSED_ABNORMALLY(1006),
      NOT_CONSISTENT(1007),
      VIOLATED_POLICY(1008),
      TOO_BIG(1009),
      NO_EXTENSION(1010),
      UNEXPECTED_CONDITION(1011),
      SERVICE_RESTART(1012),
      TRY_AGAIN_LATER(1013),
      TLS_HANDSHAKE_FAILURE(1015);

      private int code;

      private CloseCodes(int code) {
         this.code = code;
      }

      public static CloseReason.CloseCode getCloseCode(final int code) {
         if (code > 2999 && code < 5000) {
            return new CloseReason.CloseCode() {
               @Override
               public int getCode() {
                  return code;
               }
            };
         } else {
            switch (code) {
               case 1000:
                  return NORMAL_CLOSURE;
               case 1001:
                  return GOING_AWAY;
               case 1002:
                  return PROTOCOL_ERROR;
               case 1003:
                  return CANNOT_ACCEPT;
               case 1004:
                  return RESERVED;
               case 1005:
                  return NO_STATUS_CODE;
               case 1006:
                  return CLOSED_ABNORMALLY;
               case 1007:
                  return NOT_CONSISTENT;
               case 1008:
                  return VIOLATED_POLICY;
               case 1009:
                  return TOO_BIG;
               case 1010:
                  return NO_EXTENSION;
               case 1011:
                  return UNEXPECTED_CONDITION;
               case 1012:
                  return SERVICE_RESTART;
               case 1013:
                  return TRY_AGAIN_LATER;
               case 1014:
               default:
                  throw new IllegalArgumentException("Invalid close code: [" + code + "]");
               case 1015:
                  return TLS_HANDSHAKE_FAILURE;
            }
         }
      }

      @Override
      public int getCode() {
         return this.code;
      }

      // $VF: synthetic method
      private static CloseReason.CloseCodes[] $values() {
         return new CloseReason.CloseCodes[]{
            NORMAL_CLOSURE,
            GOING_AWAY,
            PROTOCOL_ERROR,
            CANNOT_ACCEPT,
            RESERVED,
            NO_STATUS_CODE,
            CLOSED_ABNORMALLY,
            NOT_CONSISTENT,
            VIOLATED_POLICY,
            TOO_BIG,
            NO_EXTENSION,
            UNEXPECTED_CONDITION,
            SERVICE_RESTART,
            TRY_AGAIN_LATER,
            TLS_HANDSHAKE_FAILURE
         };
      }
   }
}
