package com.manageengine.adssp.server.mfa.authenticators.rsa;

import org.json.JSONObject;

public interface RSAConnector {
   RSAConnector.RSAAuthnStatus setPin(String var1) throws Exception;

   RSAConnector.RSAAuthnStatus verifyPasscode(String var1) throws Exception;

   RSAConnector.RSAAuthnStatus verifyNextPasscode(String var1) throws Exception;

   void test(JSONObject var1) throws Exception;

   void clearAuthnSession() throws Exception;

   void handlePinChange(JSONObject var1) throws Exception;

   public static enum RSAAuthnStatus {
      ACCESS_OK,
      ACCESS_DENIED,
      NEXT_CODE_REQUIRED,
      NEXT_CODE_BAD,
      NEW_PIN_REQUIRED,
      PIN_ACCEPTED,
      PIN_REJECTED;
   }
}
