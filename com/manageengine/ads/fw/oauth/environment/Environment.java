package com.manageengine.ads.fw.oauth.environment;

import java.util.HashMap;

public class Environment {
   public static final Environment AZURE;
   public static final Environment AZURE_CHINA;
   public static final Environment AZURE_US_GOVERNMENT;
   public static final Environment GOOGLE;
   public static final String IDMP_URL = "https://identitymanager.manageengine.com/api/public/v1/oauth/redirect";
   private String environmentName;
   private HashMap<String, String> endpoints;

   public Environment(String environmentName, HashMap<String, String> endpoints) {
      this.environmentName = environmentName;
      this.endpoints = endpoints;
   }

   public static Environment getEnvironment(String env) throws IllegalArgumentException {
      switch (env) {
         case "AzureCloud":
            return AZURE;
         case "AzureChinaCloud":
            return AZURE_CHINA;
         case "AzureUSGovernment":
            return AZURE_US_GOVERNMENT;
         case "GoogleCloud":
            return GOOGLE;
         default:
            return null;
      }
   }

   public String getEnvironmentName() {
      return this.environmentName;
   }

   public String loginUrl() {
      return this.endpoints.get("LOGIN");
   }

   public String mailApiUrl() {
      return this.endpoints.get("MAIL_API_URL");
   }

   public String apiUrl() {
      return this.endpoints.get("API");
   }

   public String tokenProvider() {
      return this.endpoints.get("TOKEN_PROVIDER");
   }

   public String mailScope() {
      return this.endpoints.get("MAIL_SCOPE");
   }

   public String apiClassInstance() {
      return this.endpoints.get("API_MAIL_IMPL");
   }

   static {
      HashMap<String, String> azureCloud = new HashMap() {
         {
            this.put("LOGIN", "https://login.microsoftonline.com/{0}/oauth2/v2.0/authorize");
            this.put("API", "https://graph.microsoft.com");
            this.put("MAIL_API_URL", "https://graph.microsoft.com/v1.0/users/{0}/sendMail/");
            this.put("TOKEN_PROVIDER", "https://login.microsoftonline.com/{0}/oauth2/v2.0/token");
            this.put("MAIL_SCOPE", "https://outlook.office.com/SMTP.Send");
            this.put("API_MAIL_IMPL", "com.manageengine.ads.fw.mail.impl.dataprovider.ExchangeOnlineDataProvider");
         }
      };
      HashMap<String, String> azureChina = new HashMap() {
         {
            this.put("LOGIN", "https://login.partner.microsoftonline.cn/{0}/oauth2/v2.0/authorize");
            this.put("API", "https://microsoftgraph.chinacloudapi.cn");
            this.put("MAIL_API_URL", "https://microsoftgraph.chinacloudapi.cn/v1.0/users/{0}/sendMail/");
            this.put("TOKEN_PROVIDER", "https://login.partner.microsoftonline.cn/{0}/oauth2/v2.0/token");
            this.put("MAIL_SCOPE", "https://partner.outlook.cn/SMTP.Send");
            this.put("API_MAIL_IMPL", "com.manageengine.ads.fw.mail.impl.dataprovider.ExchangeOnlineDataProvider");
         }
      };
      HashMap<String, String> azureUS = new HashMap() {
         {
            this.put("LOGIN", "https://login.microsoftonline.us/{0}/oauth2/v2.0/authorize");
            this.put("API", "https://graph.microsoft.us");
            this.put("MAIL_API_URL", "https://graph.microsoft.us/v1.0/users/{0}/sendMail/");
            this.put("TOKEN_PROVIDER", "https://login.microsoftonline.us/{0}/oauth2/v2.0/token");
            this.put("MAIL_SCOPE", "https://outlook.office365.us/SMTP.Send");
            this.put("API_MAIL_IMPL", "com.manageengine.ads.fw.mail.impl.dataprovider.ExchangeOnlineDataProvider");
         }
      };
      HashMap<String, String> googleCloud = new HashMap() {
         {
            this.put("LOGIN", "https://accounts.google.com/o/oauth2/auth");
            this.put("TOKEN_PROVIDER", "https://oauth2.googleapis.com/token");
            this.put("MAIL_API_URL", "https://gmail.googleapis.com/gmail/v1/users/{0}/messages/send");
            this.put("MAIL_SCOPE", "https://mail.google.com/");
            this.put("API_MAIL_IMPL", "com.manageengine.ads.fw.mail.impl.dataprovider.GoogleMailDataProvider");
         }
      };
      AZURE = new Environment("AzureCloud", azureCloud);
      AZURE_CHINA = new Environment("AzureChinaCloud", azureChina);
      AZURE_US_GOVERNMENT = new Environment("AzureUSGovernment", azureUS);
      GOOGLE = new Environment("Google", googleCloud);
   }
}
