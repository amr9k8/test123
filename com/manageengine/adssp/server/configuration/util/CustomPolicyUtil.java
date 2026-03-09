package com.manageengine.adssp.server.configuration.util;

import com.manageengine.adssp.server.domain.DomainConstants;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Properties;
import org.json.JSONObject;

public class CustomPolicyUtil {
   public static void writePwdPolicy(String domainName, Properties pwdProps) {
      FileOutputStream pwdFilestream = null;

      try {
         String productHomeDir = System.getProperty("server.home");
         String fileName = DomainUtil.getDomainTableName(domainName) + "_PasswordPolicy.html";
         File pwdFile = new File(productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "html" + File.separator + fileName);
         String editPolicy = ADSSPPersUtil.getSyMParameter("editPwdPolicy");
         boolean allowFileWrite = false;
         if (!pwdFile.exists()) {
            pwdFile.createNewFile();
            allowFileWrite = true;
         } else if ("false".equalsIgnoreCase(editPolicy)) {
            allowFileWrite = true;
         }

         if (allowFileWrite) {
            pwdFilestream = new FileOutputStream(
               productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "html" + File.separator + fileName
            );
            OutputStreamWriter osr = new OutputStreamWriter(pwdFilestream, "UTF-8");
            BufferedWriter out = new BufferedWriter(osr);
            out.write(getPwdPolicy(pwdProps));
            out.flush();
            out.close();
            osr.close();
            pwdFilestream.close();
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         if (pwdFilestream != null) {
            try {
               pwdFilestream.close();
            } catch (Exception var17) {
               var17.printStackTrace();
            }
         }
      }
   }

   private static String getPwdPolicy(Properties pwdProps) {
      StringBuffer sb = new StringBuffer("<ul class=\"green-list ssp-pl-15 ssp-ml-0\">");
      String[] policyMsg = new String[]{
         "${adssp.domain_user.change_pwd.policy_req.min_pwd_age}",
         "${adssp.domain_user.change_pwd.policy_req.maxi_pwd_age}",
         "${adssp.domain_user.change_pwd.policy_req.min_pwd_length}",
         "${adssp.domain_user.change_pwd.policy_req.pwd_history}",
         "${adssp.domain_user.change_pwd.policy_req.pwd_complex_info}"
      };

      for (int i = 0; i < policyMsg.length; i++) {
         String policyName = DomainConstants.PWD_POLICY_ATTRIB_LIST[i];
         String policyValue = (String)pwdProps.get(policyName);
         if (policyValue != null && policyValue.length() != 0) {
            sb.append("<li class=\"ssp-mb-7\">");
            sb.append("<span class=\"ssp-make-inline-block ssp-ml-m5\">");
            sb.append(policyMsg[i]);
            sb.append("</span>");
            sb.append("</li>");
         }
      }

      sb.append("</ul>");
      return sb.toString();
   }

   public static long getMaxPwdAge(ArrayList psoList, String domainName) {
      long maxPwdAge = 0L;
      if (psoList != null) {
         String resultantPSO = (String)psoList.get(0);
         long maxPwdAgeTime = DomainHandler.getPSOProp(domainName, resultantPSO, "MAX_PWD_AGE");
         maxPwdAgeTime = -1L * maxPwdAgeTime;
         if (maxPwdAgeTime != Long.MIN_VALUE) {
            maxPwdAge = maxPwdAgeTime / 10000L;
         }
      } else {
         JSONObject policy = DomainHandler.getPolicies(domainName, 1L);
         maxPwdAge = Long.parseLong(policy.optString("maxPwdAge"));
         maxPwdAge = maxPwdAge * 24L * 60L * 60L * 1000L;
      }

      return maxPwdAge;
   }

   public static String getPwdPolicy(String domainName, String psoName) {
      return getPwdPolicy(DomainHandler.getPSOProp(domainName, psoName));
   }
}
