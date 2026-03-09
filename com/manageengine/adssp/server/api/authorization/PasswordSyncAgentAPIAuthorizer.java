package com.manageengine.adssp.server.api.authorization;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.DCConfiguration.DCConfigUtil;
import com.manageengine.ads.fw.agent.passwordmanager.PMHandler;
import com.manageengine.ads.fw.api.RestAPIAuthorization;
import com.manageengine.ads.fw.common.api.RestAPIErrorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.OTPUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class PasswordSyncAgentAPIAuthorizer implements RestAPIAuthorization, RestAPIErrorHandler {
   private static Logger logger = Logger.getLogger(PasswordSyncAgentAPIAuthorizer.class.getName());

   public boolean isAuthorized(HttpServletRequest request) throws Exception {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String domainNameFromPSA = request.getParameter("domainName");
         String domainName = DomainHandler.getMatchingDomainName(domainNameFromPSA);
         String machineName = request.getParameter("machineName");
         String machineFQDName = request.getParameter("machineFQDName");
         String time = request.getHeader("Time");
         String otp = request.getParameter("otp");
         boolean isBackwardCompatibility = ADSSPPersUtil.getSymParamInBool("IS_PSA_BACKWARD_COMPATIBILITY");
         if (!isBackwardCompatibility && otp.length() < 16) {
            logger.log(Level.SEVERE, "PasswordSyncAgentAPIAuthorizer :: isAuthorized : Older version PSA not Supported");
            throw new Exception(rb.getString("adssp.pwd_sync_agent.verification.verification_failed"));
         } else {
            String version = getVersion(domainNameFromPSA, machineName);
            if (StrUtil.isEmpty(version) || version.equals("0")) {
               version = request.getParameter("version");
               version = StrUtil.isEmpty(version) ? "0" : version;
            }

            logger.log(
               Level.SEVERE,
               "PasswordSyncAgentAPIAuthorizer :: isAuthorized : Sync Agent Version - " + version + ", PSA Backward Compatibility - " + isBackwardCompatibility
            );
            ArrayList<String> allowedDCList = new ArrayList<>();
            allowedDCList.add(machineName);
            allowedDCList.add(machineFQDName);
            JSONObject verificationResult = verifyAgent(domainName, allowedDCList, time, otp, version);
            if (!verificationResult.optBoolean("STATUS")) {
               logger.log(Level.SEVERE, "PasswordSyncAgentAPIAuthorizer :: isAuthorized : API verification failed -" + verificationResult.optString("MESSAGE"));
               throw new Exception(rb.getString(verificationResult.optString("MESSAGE")));
            } else {
               return true;
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "PasswordSyncAgentAPIAuthorizer :: isAuthorized : Exception - ", (Throwable)var13);
         throw var13;
      }
   }

   public static String getVersion(String domainName, String machineName) throws Exception {
      try {
         Criteria crit = new Criteria(new Column("ADSAgentDetails", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(new Column("ADSAgentDetails", "MACHINE_NAME"), machineName, 0));
         return (String)DBUtil.getColumnValue("ADSAgentDetails", "VERSION", crit);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "PasswordSyncAgentAPIAuthorizer :: getVersion : Exception - " + var4.getMessage(), (Throwable)var4);
         throw var4;
      }
   }

   public void cleanupTask(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) {
   }

   private static JSONObject verifyAgent(String domainName, ArrayList allowedDCList, String time, String otpFromReq, String version) {
      JSONObject result = new JSONObject();
      Boolean status = false;
      String statusMsg = "";

      try {
         if (!StrUtil.isEmpty(time)) {
            Long requsetTime = Long.valueOf(time);
            if (new Date().getTime() / 1000L - requsetTime < 45L && requsetTime - new Date().getTime() / 1000L < 45L) {
               String generatedOtp = getCurrentOTP(requsetTime, version);
               if (generatedOtp.isEmpty()) {
                  statusMsg = "adssp.pwd_sync_agent.verification.verification_failed";
               } else if (generatedOtp.equalsIgnoreCase(String.valueOf(otpFromReq))) {
                  if (!DCConfigUtil.isDCExistInDomain(domainName, allowedDCList)) {
                     statusMsg = "adssp.pwd_sync_agent.verification.invalid_domain";
                  } else {
                     status = true;
                     statusMsg = "SUCCESS";
                  }
               } else {
                  statusMsg = "adssp.pwd_sync_agent.verification.verification_failed";
               }
            } else {
               logger.log(
                  Level.SEVERE,
                  "PMHandler :: verifyAgent : Time varies more than 45 seconds: Invalid request or the time is not in sync between the domain controller and ADSelfService Plus server"
               );
               statusMsg = "adssp.pwd_sync_agent.verification.invalid_time_setting";
            }
         } else {
            logger.log(Level.SEVERE, "PMHandler :: verifyAgent : Invalid Date header received from Agent");
            statusMsg = "adssp.pwd_sync_agent.verification.verification_failed";
         }
      } catch (Exception var10) {
         statusMsg = "adssp.pwd_sync_agent.verification.unexpected_error";
         logger.log(Level.SEVERE, "Exception occurred while computing the OTP for updating Sync agent details" + var10.getMessage(), (Throwable)var10);
      }

      result.put("STATUS", status);
      result.put("MESSAGE", statusMsg);
      return result;
   }

   private static String getCurrentOTP(long time, String version) {
      try {
         ByteBuffer buffer = ByteBuffer.allocate(8);
         buffer.putLong(time);
         byte[] timeBytes = buffer.array();
         JSONObject otpDetails = PMHandler.getOTPAlgorithm();
         if (otpDetails != null && !StrUtil.isEmpty(otpDetails.optString("SECRET_KEY"))) {
            String accessKeyStr = otpDetails.optString("SECRET_KEY");
            byte[] accessKeyBytes = accessKeyStr.getBytes(StandardCharsets.US_ASCII);
            int otpLength = Float.parseFloat(version) >= 2.2 ? 16 : 6;
            return OTPUtil.generateOTP(timeBytes, (String)otpDetails.get("ALGORITHM"), accessKeyBytes, otpLength);
         } else {
            logger.log(Level.SEVERE, "OTP details Empty - Failed");
            return "";
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception occurred while computing the OTP for updating Sync agent details" + var9.getMessage(), (Throwable)var9);
         return "";
      }
   }

   public Properties getErrorProperties(String errorCode) {
      return this.getErrorProperties(errorCode, null);
   }

   public Properties getErrorProperties(String errorCode, Properties params) {
      Properties props = new Properties();

      try {
         props.put("STATUS_MSG", errorCode);
         props.put("STATUS", "Failed");
         logger.log(Level.SEVERE, "RadiusMFAAPIAuthorizer :: getErrorProperties : errorCode - " + errorCode);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the getErrorProperties::" + var5.getMessage(), (Throwable)var5);
      }

      return props;
   }
}
