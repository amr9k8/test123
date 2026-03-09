package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class VerificationCode {
   private static Logger logger = Logger.getLogger(VerificationCode.class.getName());

   public static void register(HttpServletRequest request, Long loginId, Long policyId, String domainName, String logonName) throws Exception {
      String errorMessage = "";
      String[] notIds = new String[]{"4", "5"};
      Hashtable notify = APCUtil.getPolNotVals(policyId, notIds);
      Long isMailEnabled = (Long)((Hashtable)notify.get(4L)).get("ENABLED");
      Long isSmsEnabled = (Long)((Hashtable)notify.get(5L)).get("ENABLED");
      if (isMailEnabled.equals(1L)) {
         registerEmailAddress(request, loginId);
      }

      if (isSmsEnabled.equals(1L)) {
         registerMobileNumber(request, domainName, loginId, logonName);
      }
   }

   public static void registerEmailAddress(HttpServletRequest request, Long loginId) throws Exception {
      String[] ids = request.getParameterValues("otherMailAddress");
      String mailIds = "";

      for (String mailId : ids) {
         if (!mailId.equals("")) {
            mailId = mailId + ",";
         }

         mailIds = mailIds + mailId;
      }

      Hashtable hash = new Hashtable();
      hash.put("EMAIL_ADDRESSES", mailIds);
      UserUtil.setUserPersonal(loginId, hash);
   }

   public static void registerMobileNumber(HttpServletRequest request, String domainName, Long loginId, String logonName) throws Exception {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String sid = UserUtil.getReqUserAttribute(loginId, "SID_STRING");
         if (sid == null) {
            String[] attrs = new String[]{"objectSID"};
            Properties p = UserUtil.getUserObjectDetails(logonName, domainName, attrs);
            sid = (String)p.get("objectSID");
         }

         String[] otherMobile = request.getParameterValues("otherMobile");
         ArrayList vals = new ArrayList();

         for (String num : otherMobile) {
            vals.add(num);
         }

         ArrayList setAttributeList = new ArrayList();
         Properties p = new Properties();
         p.put("DATA_HANDLER_TYPE", new Long(3L));
         p.put("ATTRIB_VALUE_COUNT", new Long(vals.size()));
         p.put("ATTRIB_LDAP_NAME", "otherMobile");
         if (vals.size() == 1) {
            p.put("ATTRIB_VALUE", otherMobile[0]);
         } else {
            p.put("ATTRIB_VALUE", vals);
         }

         p.put("DATA_TYPE", 1L);
         setAttributeList.add(p);
         ADHandler.modifyUser(domainName, 1L, sid, logonName, setAttributeList, new ArrayList(), null, new ArrayList(), null, null);
      } catch (NativeException var12) {
         logger.log(Level.INFO, "Native Exception Thrown by SearchAndModifyUser.................");
         String message = rb.getString("adssp.domain_user_reg.vc_mobile_fail.text") + " : " + var12.getExceptionMsg();
         throw new Exception(message);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public static void loadRegisteredVC(HttpServletRequest request, Long loginId, Long policyId, String domainName, String logonName) {
      try {
         String[] notIds = new String[]{"4", "5"};
         Hashtable notify = APCUtil.getPolNotVals(policyId, notIds);
         Long isMailEnabled = (Long)((Hashtable)notify.get(4L)).get("ENABLED");
         Long isSmsEnabled = (Long)((Hashtable)notify.get(5L)).get("ENABLED");
         if (isMailEnabled.equals(1L)) {
            ArrayList ids = new ArrayList();
            String[] ele = new String[]{"EMAIL_ADDRESSES"};
            Hashtable mailIdArr = UserUtil.getUserPersonal(loginId, ele);
            if (!mailIdArr.isEmpty()) {
               String[] mailIds = ((String)mailIdArr.get("EMAIL_ADDRESSES")).split(",");

               for (String id : mailIds) {
                  if (!id.equals("-")) {
                     ids.add(id);
                  }
               }
            }

            request.setAttribute("MailIdList", ids);
            request.setAttribute("isEmailEnabled", 1L);
            ArrayList attList = new ArrayList();
            attList.add("mail");
            Properties p = UserUtil.getObjValList(logonName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attList);
            if (!p.isEmpty()) {
               ArrayList mailList = (ArrayList)p.get("mail");
               request.setAttribute("mail", (String)mailList.get(0));
            }
         }

         if (isSmsEnabled.equals(1L)) {
            ArrayList attList = new ArrayList();
            attList.add("otherMobile");
            ArrayList mobList = (ArrayList)UserUtil.getObjValList(logonName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attList)
               .get("otherMobile");
            request.setAttribute("MobileList", mobList);
            request.setAttribute("isMobileEnabled", 1L);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }
}
