package com.manageengine.idmf.fw.mfa;

import org.json.JSONArray;
import org.json.JSONObject;

public interface MFADataProviderInterface {
   boolean sendMail(JSONObject var1) throws Exception;

   String getFormattedDate(Long var1, Long var2) throws Exception;

   boolean isMailSettingsConfigured() throws Exception;

   boolean isBackupVerificationCodeEnabled(Long var1) throws Exception;

   int getBackupVerificationCodeLength() throws Exception;

   String getBackupVerificationCodeExportContent(Long var1, JSONArray var2, String var3) throws Exception;

   String getBackupVerificationCodeMailContent(Long var1, JSONArray var2, String var3) throws Exception;

   StringBuilder getBackupVerificationCodePrintContent(Long var1, JSONArray var2, String var3) throws Exception;

   String getBackupCodeDownloadFileName(Long var1) throws Exception;

   void auditBackupCodeGeneration(JSONObject var1, Long var2, int var3) throws Exception;
}
