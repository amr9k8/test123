package com.adventnet.tools.prevalent;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ConnectException;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Logger;
import javax.net.ssl.HttpsURLConnection;
import javax.xml.bind.DatatypeConverter;

public class GetSalesLink {
   private static Logger logger = Logger.getLogger(GetSalesLink.class.getName());
   private Properties licProperties = null;
   private int errorCode = 0;

   public GetSalesLink() {
      this.loadProperties();
   }

   private void loadProperties() {
      try {
         File fileName = new File(LUtil.getDir() + File.separator + "lib" + File.separator + "lic.properties");
         if (fileName.exists()) {
            this.licProperties = new Properties();
            this.licProperties.load(new FileInputStream(fileName));
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public String getSalesLink() {
      try {
         if (this.allowRenewalLinkGeneration()) {
            StringBuffer queryParams = new StringBuffer();
            queryParams.append("ic=false&");
            queryParams.append("reqstr=" + DatatypeConverter.printBase64Binary(this.getInputData().getBytes("UTF-8")));
            String url = this.licProperties.getProperty("quote_store_link") + "?" + queryParams.toString();
            logger.info("url -> " + url);
            String response = this.secureConnect(url, new Properties(), "GET", null).trim();
            logger.info("url -> " + url);
            if (response.contains("\"result\":\"success\"")) {
               response = response.substring(0, response.lastIndexOf("}"));
               return response + ",\"subscriptiontype\":\"" + this.getSubscriptionType() + "\"}";
            }
         }
      } catch (ConnectException var4) {
         this.errorCode = 2004;
         var4.printStackTrace();
      } catch (Exception var5) {
         this.errorCode = 2005;
         var5.printStackTrace();
      }

      return this.getErrorResponse();
   }

   private String getErrorResponse() {
      return "{\"result\":\"failed\",\"subscriptiontype\":\"" + this.getSubscriptionType() + "\",\"errorcode\":" + this.errorCode + "}";
   }

   private String getSubscriptionType() {
      return Wield.getInstance().getEvaluationExpiryDate().equals("never") ? "AMS" : "AS";
   }

   private String secureConnect(String reqUrl, Properties headers, String method, Object payLoad) throws Exception {
      URL url = new URL(reqUrl);
      HttpsURLConnection urlConn = (HttpsURLConnection)url.openConnection();
      urlConn.setRequestMethod(method);
      urlConn.setAllowUserInteraction(false);
      urlConn.setDoOutput(true);

      for (String headerName : headers.stringPropertyNames()) {
         urlConn.setRequestProperty(headerName, headers.getProperty(headerName));
      }

      if (payLoad != null) {
         OutputStreamWriter wr = new OutputStreamWriter(urlConn.getOutputStream());

         try {
            wr.write(payLoad.toString());
         } catch (Exception var12) {
            var12.printStackTrace();
         } finally {
            wr.flush();
         }
      }

      if (urlConn.getResponseCode() == 200) {
         return this.readFromStream(urlConn.getInputStream()).toString();
      } else {
         logger.info("Error while making request -- " + this.readFromStream(urlConn.getErrorStream()));
         return null;
      }
   }

   private StringBuffer readFromStream(InputStream ins) {
      BufferedReader in = null;
      StringBuffer sb = null;

      try {
         if (ins != null) {
            sb = new StringBuffer();
            in = new BufferedReader(new InputStreamReader(ins));
            String line = null;

            while ((line = in.readLine()) != null) {
               sb.append(line).append("\n");
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         try {
            if (in != null) {
               in.close();
            }
         } catch (Exception var12) {
         }
      }

      return sb;
   }

   private String getInputData() {
      StringBuffer retData = new StringBuffer();
      retData.append("{'id':" + this.getLicenseID() + ",");
      String[] moduleArr = this.licProperties.getProperty("module_to_pass").split(",");

      for (String module : moduleArr) {
         Properties moduleProp = Wield.getInstance().getModuleProperties(module);

         for (String propertie : moduleProp.stringPropertyNames()) {
            retData.append("'" + propertie + "':'" + moduleProp.getProperty(propertie) + "',");
         }
      }

      retData.append("'email':'" + Wield.getInstance().getModuleProperties("LicenseDetails").getProperty("PrimaryContact") + "',");
      retData.append("'product':'" + Wield.getInstance().getProductName() + "',");
      retData.append("'expiry':'" + Wield.getInstance().getUserType() + "'}");
      return retData.toString();
   }

   public boolean allowRenewalLinkGeneration() throws Exception {
      long daysDiffToAllowLinkGeneration = Integer.parseInt(this.licProperties.getProperty("days_before_quote_generation_allowed"));
      long numDaysToLicenseExpiry = 0L;
      if (!Wield.getInstance().getEvaluationExpiryDate().equals("never")) {
         numDaysToLicenseExpiry = Wield.getInstance().getEvaluationDays();
      } else {
         String amsExpiry = Wield.getInstance().getAMSExpiry();
         if (amsExpiry != null) {
            numDaysToLicenseExpiry = this.getDifferenceInDate(amsExpiry);
         }
      }

      if (Wield.getInstance().getUserType().equals("T") || Wield.getInstance().getUserType().equals("F")) {
         this.errorCode = 2000;
         return false;
      } else if (this.getLicenseID() <= 0L) {
         this.errorCode = 2001;
         return false;
      } else if (!this.isAllowedCustomUserType(Wield.getInstance().getCustomUserType())) {
         this.errorCode = 2002;
         return false;
      } else if (numDaysToLicenseExpiry > daysDiffToAllowLinkGeneration) {
         this.errorCode = 2003;
         return false;
      } else {
         return true;
      }
   }

   private long getLicenseID() {
      try {
         if (Wield.getInstance().getModuleProperties("LicenseDetails") != null) {
            return Long.parseLong(Wield.getInstance().getModuleProperties("LicenseDetails").getProperty("LicenseID"));
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return -1L;
   }

   private boolean isAllowedCustomUserType(String userType) {
      String[] exludeUserTypes = this.licProperties.getProperty("exlude_user_type").toString().split(",");

      for (String excludeUserType : exludeUserTypes) {
         if (excludeUserType.equalsIgnoreCase(userType)) {
            return false;
         }
      }

      return true;
   }

   public long getDifferenceInDate(String expiryDate) throws Exception {
      long difference = 0L;

      try {
         long reminder = this.dateInLong(expiryDate, "yyyy-MM-dd");
         difference = reminder - System.currentTimeMillis();
         return Long.valueOf(difference / 86400000L);
      } catch (Exception var6) {
         var6.printStackTrace();
         throw new Exception("not able to find diffin days");
      }
   }

   public long dateInLong(String st, String format) {
      long dateInLong = 0L;
      SimpleDateFormat formatter = new SimpleDateFormat(format);

      try {
         Date mailDate = formatter.parse(st);
         dateInLong = mailDate.getTime();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return dateInLong;
   }
}
