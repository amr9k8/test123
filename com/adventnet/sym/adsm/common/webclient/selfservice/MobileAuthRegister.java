package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.selfservice.MobileAuthHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.Hashtable;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class MobileAuthRegister {
   public static void register(HttpServletRequest request, Long loginId, Long policyId) {
      HttpSession session = request.getSession();
      String secretKey = (String)session.getAttribute("SECRET_KEY");
      String tableName = "SSPMobileAuthenticator";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         DataObject dobj = CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
         if (dobj.isEmpty()) {
            Row r = new Row(tableName);
            r.set("LOGIN_ID", loginId);
            r.set("SECRET_KEY", secretKey);
            dobj.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).add(dobj);
         } else {
            Row r = dobj.getFirstRow(tableName);
            r.set("SECRET_KEY", secretKey);
            dobj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dobj);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void loadRegisteredSK(HttpServletRequest request) {
      try {
         String msg = (String)request.getAttribute("messageType");
         if (msg == null || !msg.equals("error")) {
            JSONObject jObject = MobileAuthHandler.getKey(request);
            String secretKey = (String)jObject.get("AUTH_SECRET_KEY");
            request.setAttribute("SecretKey", secretKey);
            HttpSession session = request.getSession();
            session.setAttribute("SECRET_KEY", secretKey);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static Hashtable validateTOTP(String strCode, String secretKey, JSONObject details) {
      Hashtable hash = new Hashtable();
      String status = "success";
      String statusMsg = "adssp.common.text.success";
      Long time = System.currentTimeMillis();
      String varianceStr = ADSSPPersUtil.getSyMParameter("TOTP_AUTH_VARIANCE");
      int variance = varianceStr != null ? TOTPUtil.getVariance(Integer.valueOf(varianceStr)) : 4;
      Long loginId = details.optLong("LOGIN_ID");
      Long[] loginIds = new Long[]{loginId};
      Long factorConfigId = details.optLong("FACTOR_CONFIG_ID");
      JSONObject configDetails = details.optJSONObject("CONFIG_DETAILS");
      if (!strCode.isEmpty()) {
         try {
            boolean isValid = TOTPUtil.verifyCode(secretKey, strCode, time, configDetails);
            if (isValid) {
               TOTPUtil.clearUsedTOTPBuffer(loginIds, factorConfigId);
               if (!TOTPUtil.isTOTPUsed(
                  strCode, variance, time, configDetails.optInt("EXPIRY_TIME"), loginId, factorConfigId, configDetails.optLong("CONFIG_ID")
               )) {
                  TOTPUtil.addUsedTOTPToBuffer(
                     loginId, factorConfigId, configDetails.optLong("CONFIG_ID"), configDetails.optLong("VERIFIED_TIME_STAMP"), strCode
                  );
               } else {
                  status = "error";
                  statusMsg = "adssp.domain_user.enrollment.auth.alert_used_totp";
               }
            } else {
               status = "error";
               statusMsg = "adssp.domain_user.enrollment.totp_auth.invalid_code";
            }
         } catch (NumberFormatException var14) {
            status = "error";
            statusMsg = "adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here";
         } catch (Exception var15) {
            var15.printStackTrace();
            status = "error";
            statusMsg = "adssp.mfa.domain_user.mobile_app_authenticator.exception_occured";
         }
      } else {
         status = "error";
         statusMsg = "adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here";
      }

      hash.put("errorStatus", status);
      hash.put("errorMessage", statusMsg);
      return hash;
   }
}
