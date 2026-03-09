package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class Office365Authentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   private ProcessBuilder pb;
   Process p;
   boolean closed = false;
   PrintWriter writer;
   static PowerShellStreamHandler outStream;
   static PowerShellStreamHandler errStream;
   public static String authMode = "OAuthVerification";

   public Office365Authentication() {
      this.host = null;
      this.status = new JSONObject();
   }

   Office365Authentication(String[] commandList) {
      this.pb = new ProcessBuilder(commandList);

      try {
         this.p = this.pb.start();
      } catch (IOException var4) {
         throw new RuntimeException("Cannot execute PowerShell.exe", var4);
      }

      this.writer = new PrintWriter(new OutputStreamWriter(new BufferedOutputStream(this.p.getOutputStream())), true);
      outStream = new PowerShellStreamHandler(this.p.getInputStream(), System.out);
      errStream = new PowerShellStreamHandler(this.p.getErrorStream(), System.out);
      Thread outThread = new Thread(outStream);
      Thread errThread = new Thread(errStream);
      outThread.start();
      errThread.start();
   }

   public void execute(String command) {
      if (!this.closed) {
         this.writer.println(command);
         this.writer.flush();
      } else {
         throw new IllegalStateException("Power console has ben closed.");
      }
   }

   public void close() throws IOException {
      try {
         this.execute("exit");
         this.p.waitFor();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }

   private String getUserName(String userName, String domain) {
      if (!StrUtil.isValidEmailID(userName)) {
         userName = userName + "@" + domain;
      }

      return userName;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Office365Exception, IOException {
      String authType = details.optString("AZURE_AUTHENTICATION_TYPE", "PASS_AUTH");
      if (authType.equalsIgnoreCase("PASS_AUTH")) {
         String domainName = details.optString("DOMAIN_NAME");
         String userName = details.optString("USER_NAME");
         String password = details.optString("PASSWORD");
         userName = this.getUserName(userName, domainName);
         return this.authenticate(userName, password);
      } else {
         Office365Handler office365Handler = new Office365Handler();
         JSONObject credentials = office365Handler.getCredentials(details);
         credentials.put("grant_type", "client_credentials");
         credentials.put("scope", IDMConstants.MICROSOFT_OAUTH_DEFAULT_SCOPE.get(details.optString("AZURE_ENVIRONMENT", "AzureCloud")));
         credentials.put("environment", details.optString("AZURE_ENVIRONMENT", "AzureCloud"));
         return office365Handler.getAccessToken(credentials).isValid();
      }
   }

   private boolean authenticate(String userName, String password) throws Office365Exception, IOException {
      String cmd = System.getProperty("os.arch").equalsIgnoreCase("x86") ? "C:\\Windows\\Sysnative\\WindowsPowerShell\\v1.0\\powershell.exe" : "powershell.exe";
      Office365Authentication pc = new Office365Authentication(new String[]{cmd, "-NoExit", "-Command", "-"});
      String scriptText = "import-module MSOnline\r\n$Username = "
         + IDMCommonUtil.encodePSParam(userName)
         + "\r\n$Password = ConvertTo-SecureString -AsPlainText "
         + IDMCommonUtil.encodePSParam(password)
         + " -Force\r\n$Livecred = New-Object System.Management.Automation.PSCredential $Username, $Password\r\nConnect-MsolService -Credential $Livecred\r\n";
      pc.execute(scriptText);
      pc.close();
      if (errStream.output == null) {
         return true;
      } else {
         if (errStream.output != null) {
            if (errStream.output.contains("no valid module file")) {
               this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00032"));
            } else if (errStream.output.contains("Your password must be changed")) {
               this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
            } else {
               this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
            }
         } else {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
         }

         throw new Office365Exception((String)this.status.get("eSTATUS"));
      }
   }
}
