package com.manageengine.idmf.fw.mail;

import java.util.HashMap;
import java.util.List;
import org.json.JSONObject;

public class IDMBaseMailerImpl implements IDMMailerInterface {
   @Override
   public String getFromAddress() {
      return "";
   }

   @Override
   public String getCurrentUserEmail() {
      return "";
   }

   @Override
   public String getEmailBody() {
      return "";
   }

   @Override
   public String getEmailBodyText() {
      return "";
   }

   @Override
   public String getEmailBodyHTML() {
      return "";
   }

   @Override
   public List<String> getToAddresses() {
      return null;
   }

   @Override
   public List<String> getCcAddresses() {
      return null;
   }

   @Override
   public HashMap<String, String> getHTTPHeaders() {
      return null;
   }

   @Override
   public List<HashMap<String, Object>> getMacroMap(IDMMailerInfo mailInfo) {
      return null;
   }

   @Override
   public boolean sendMail(IDMMailerInfo mailInfo) {
      return false;
   }

   @Override
   public boolean sendMail(IDMMailerInfo mailInfo, JSONObject additionalParams) {
      return false;
   }

   @Override
   public boolean sendSyncMail(IDMMailerInfo mailInfo, JSONObject additionalParams) {
      return false;
   }
}
