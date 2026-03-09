package com.adventnet.sym.adsm.common.server.mysql;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.StandAlonePersistence;
import com.adventnet.persistence.cache.CacheManager;
import com.adventnet.persistence.cache.CacheRepository;
import com.adventnet.persistence.cache.CacheRepositoryImpl;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.ChangePasswordHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.reports.enrollment.EnrollmentReportHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.util.Scanner;
import org.json.JSONObject;

public class ResetADSSPPassword {
   private String separator;

   public ResetADSSPPassword() {
      this.separator = File.separator;
   }

   public static void main(String[] args) throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);

      try {
         String password = null;
         if (args.length != 0 && !StringUtil.isEmpty(args[0])) {
            password = args[0];
         } else {
            password = "admin";
         }

         resetAdminPassword(password);
      } catch (Exception var3) {
         out.println("ADSelfService Plus default admin password reset has failed. " + var3.getMessage());
      }
   }

   private static void resetAdminPassword(String adminPassword) throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

      try {
         standAlonePersistence.startServer();
         String loginName = "admin";
         String serviceName = ADSMPersUtil.getServiceName(loginName);
         JSONObject reportData = new JSONObject();
         reportData.put("SELECT_FULLY_ENROLLED_USERS", true);
         reportData.put("SELECT_PARTIALLY_ENROLLED_USERS", true);
         Wield.getInstance().validateInvoke("License Agreement", System.getProperty("server.home"), false, "lib", true);
         if (!adminPassword.equals("admin")) {
            boolean isValidPassword = false;
            if (LicenseManager.getInstance().isModuleLicensed((String)LicenseManager.TOTAL_COMPONENTS.get(2))) {
               new JSONObject();
               Long policyId = PolicyHandler.getTechnicianPolicyID();
               JSONObject str = PPEHandler.validatePasswordPolicy(adminPassword, "", policyId, loginName);
               isValidPassword = str.optBoolean("pwdCheckResult");
            } else {
               isValidPassword = LicenseUtil.isFreeToolModule();
               if (adminPassword.length() < 8) {
                  throw new Exception("Password must contain at least 8 characters.");
               }
            }

            if (!isValidPassword) {
               throw new Exception("Password doesn't satisfy Password Policy Condition");
            }
         }

         AuthUtil.changePasswordForUser(loginName, serviceName, null, adminPassword, "ADSelfService Plus Authentication");
         if (LicenseManager.getInstance().isModuleLicensed((String)LicenseManager.TOTAL_COMPONENTS.get(2))) {
            Scanner sc = new Scanner(System.in);
            out.println("Do you want to disenroll MFA for default admin (Y/N) ? ");
            String str = sc.nextLine();
            if (str.equalsIgnoreCase("Y") || str.equalsIgnoreCase("yes")) {
               String[] loginNameArray = new String[]{loginName};
               reportData.put("USER_AGENT", MFAAudit.getSystemBasedUserAgentVal());
               reportData.put("IP_ADDRESS", InetAddress.getLocalHost().getHostAddress());
               reportData.put("HOST", InetAddress.getLocalHost().getHostName());
               reportData.put("INITIATED_BY", loginName);
               reportData.put("INITIATER_DOMAIN_NAME", "ADSelfService Plus Authentication");
               reportData.put("DIS_ENROLL_MODULE_NAME", "SELF_DISENROLLMENT");
               EnrollmentReportHandler.processDisEnrollment("ADSelfService Plus Authentication", loginNameArray, 2097150L, reportData, null);
            }
         }

         if (adminPassword.equals("admin")) {
            CacheRepository cacheRespository = new CacheRepositoryImpl();
            cacheRespository.initialize(-1, true);
            CacheManager.setCacheRepository(cacheRespository);
            ADSSPPersUtil.updateSymDefaultAdminPasswordFlag(true, true);
            Wield.getInstance().validateInvoke("License Agreement", System.getProperty("server.home"), false, "lib", true);
            ChangePasswordHandler.mandateForceResetPassword();
         } else {
            Long productId = CommonUtil.getProductId();
            ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "false");
            ADSSPPersUtil.updateSymDefaultAdminPasswordFlag(true, false);
         }
      } catch (Exception var16) {
         out.println("ADSelfService Plus default admin password reset has failed." + var16);
         throw new Exception(var16);
      } finally {
         try {
            standAlonePersistence.stopDB();
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }

      out.println("Password Changed to '" + adminPassword + "'.");
      System.exit(0);
   }
}
