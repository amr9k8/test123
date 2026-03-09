package com.manageengine.adssp.client.license;

import com.adventnet.sym.adsm.common.webclient.api.LicenseMgr;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.license.LicenseXMLParser;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.ChangePasswordHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.metrack.METrackScheduler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseServlet {
   private static volatile LicenseServlet instance = null;
   private static final Logger LOGGER = Logger.getLogger(LicenseServlet.class.getName());
   private static final String NOTIFY_ADMIN_REG = "NOTIFY_ADMIN_REG";
   private static final String ADMIN_MAIL = "FREE_TOOL_REG_MAIL";
   private static final String NOTIFY_REG_STATUS = "NOTIFY_REG_STATUS";

   public static LicenseServlet getInstance() {
      if (instance == null) {
         synchronized (LicenseServlet.class) {
            if (instance == null) {
               instance = new LicenseServlet();
            }
         }
      }

      return instance;
   }

   private LicenseServlet() {
   }

   public void getLicenseDetails(HttpServletRequest request, HttpServletResponse response) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject licenseSettings = new JSONObject();

      try {
         if (LicenseManager.isEnterprise()) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         licenseSettings = LicenseUtil.getLicenseDetails(request);
         if (licenseSettings.has("NO_OF_USERS")) {
            String noOfUsers = (String)licenseSettings.get("NO_OF_USERS");
            if (Integer.parseInt(noOfUsers) >= 1000000) {
               licenseSettings.put("NO_OF_USERS", rb.getString("adssp.tab.license.text.unlimited_license"));
            }
         }
      } catch (ADSSPException var6) {
         licenseSettings.put("eSTATUS", var6.getMessage());
         LOGGER.log(Level.SEVERE, "AD360License Applied already :: " + rb.getString(var6.getMessage()), (Throwable)var6);
      } catch (Exception var7) {
         var7.printStackTrace();
         LOGGER.log(Level.WARNING, "Exception while loading upgrade license page ", (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, licenseSettings.toString());
   }

   public void upgradeLicense(HttpServletRequest request, HttpServletResponse response) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject status = new JSONObject();
      String upgradeStatus = null;

      try {
         if (LicenseManager.isEnterprise()) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         if (!ClusterUtil.isFileUpdateAllowed()) {
            status.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, status);
            return;
         }

         String licensePath = null;
         File file = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
         String fileName = null;
         if (file != null) {
            fileName = file.getName();
         }

         if (fileName != null) {
            try {
               licensePath = LicenseUtil.storeFile(fileName, file);
            } catch (Exception var12) {
               upgradeStatus = "adssp.tabcomponents.license.permission_denied_store_file";
               status.put("eSTATUS", upgradeStatus);
               LOGGER.log(Level.WARNING, "Exception while storing the license file ", (Throwable)var12);
            }

            JSONObject licenseDetails = com.manageengine.ads.fw.license.LicenseManager.getLicenseDetails();
            upgradeStatus = LicenseUtil.upgradeLicense(request, licensePath);
            String successStatus = "adssp.tabcomponents.license.upgraded";
            boolean isFreeTool = LicenseManager.getInstance().isFreeTool();
            status.put("IS_FREE_TOOL", isFreeTool);
            if (!upgradeStatus.equals(successStatus) && successStatus.equals(upgradeAD360License(request, licensePath))) {
               upgradeStatus = successStatus;
            }

            if (upgradeStatus.equals(successStatus)) {
               LicenseMgr.handleParentAppLicense(licensePath, licenseDetails);
            }
         }

         if (upgradeStatus == null) {
            upgradeStatus = "adssp.tabcomponents.license.contact_sales";
         }

         if (upgradeStatus.equals("adssp.tabcomponents.license.upgraded")) {
            ADSSPRoleHandler.updateTabsForCurrentUser(request);
            ChangePasswordHandler.handleForceResetPassword();
            status.put("sSTATUS", upgradeStatus);
         } else {
            status.put("eSTATUS", upgradeStatus);
         }
      } catch (ADSSPException var13) {
         status.put("eSTATUS", var13.getMessage());
         LOGGER.log(Level.SEVERE, "AD360License Applied already :: " + rb.getString(var13.getMessage()), (Throwable)var13);
      } catch (Exception var14) {
         LOGGER.log(Level.WARNING, "Exception while upgrading the license file ", (Throwable)var14);
      }

      request.setAttribute("upgradestatus", upgradeStatus);
      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, status);
   }

   public void getLicenseConsumptionDetails(HttpServletRequest request, HttpServletResponse response) {
      int licenseConsumptionDetails = 0;
      JSONObject responseObj = new JSONObject();
      licenseConsumptionDetails = LicenseComponentUtil.getTotalActiveUsers();
      responseObj.put("NUMBER_OF_ACTIVE_USERS", licenseConsumptionDetails);
      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public static String upgradeAD360License(HttpServletRequest request, String licensePath) {
      String upgradeStatus = null;

      try {
         LicenseXMLParser xmlParser = new LicenseXMLParser(licensePath);
         if (xmlParser.isComponentPresent("ManageEngine ADSelfService Plus")) {
            LOGGER.log(Level.INFO, "AD360 License : ADSSP License is available! Going to upgrade ADSSP");
            String adsspLicense = xmlParser.getComponentLicense("ManageEngine ADSelfService Plus");
            com.manageengine.ads.fw.license.LicenseManager licenseManager = new com.manageengine.ads.fw.license.LicenseManager(
               "ManageEngine ADSelfService Plus", adsspLicense
            );
            upgradeStatus = LicenseUtil.upgradeLicense(request, licenseManager.getLicenseFileLocation());
         }
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, "Exception while upgrading the AD360 license");
      }

      return upgradeStatus;
   }

   public void changeFeaturesStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         if (LicenseManager.isEnterprise()) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         String show = request.getParameter("show");
         if (show != null && show.equalsIgnoreCase("true")) {
            LicenseUtil.changeFeaturesStatus("true");
         } else {
            LicenseUtil.changeFeaturesStatus("false");
         }

         HttpSession session = request.getSession();
         Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
         JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_TABS");
         if (availableTabs != null && availableTabs.length() > 0) {
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            Long policyId = (Long)session.getAttribute("POLICY_ID");
            ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
            aaaDetails.put("AVAILABLE_TABS", ADSSPRoleHandler.getTabsForRole(loginId, policyId, adsspRoles));
            aaaDetails.remove("AVAILABLE_LHS_MENUS");
            session.setAttribute("ADMP_AAA_DETAILS", aaaDetails);
         }
      } catch (ADSSPException var12) {
         status.put("eSTATUS", var12.getMessage());
         LOGGER.log(Level.SEVERE, "AD360License Applied already :: " + rb.getString(var12.getMessage()), (Throwable)var12);
      } catch (Exception var13) {
         var13.printStackTrace();
         LOGGER.log(Level.WARNING, "Exception while changing all features status ", (Throwable)var13);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void registerAdmin(HttpServletRequest request, HttpServletResponse response) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         if (LicenseManager.isEnterprise()) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         String choice = request.getParameter("choice");
         if (choice != null && choice.equalsIgnoreCase("register")) {
            String mail = request.getParameter("email");
            ADSSPPersUtil.updateSyMParameter("NOTIFY_ADMIN_REG", "deny");
            ADSSPPersUtil.updateSyMParameter("NOTIFY_REG_STATUS", "deny");
            ADSSPPersUtil.updateSyMParameter("FREE_TOOL_REG_MAIL", mail);
            METrackScheduler track = new METrackScheduler();
            track.uploadData();
         } else if (choice != null && choice.equalsIgnoreCase("deny")) {
            ADSSPPersUtil.updateSyMParameter("NOTIFY_ADMIN_REG", "deny");
            ADSSPPersUtil.updateSyMParameter("NOTIFY_REG_STATUS", "deny");
         } else if (choice != null && choice.equalsIgnoreCase("later")) {
            ADSSPPersUtil.updateSyMParameter("NOTIFY_ADMIN_REG", String.valueOf(System.currentTimeMillis()));
            ADSSPPersUtil.updateSyMParameter("NOTIFY_REG_STATUS", "later");
         }
      } catch (ADSSPException var8) {
         status.put("eSTATUS", var8.getMessage());
         LOGGER.log(Level.SEVERE, "AD360License Applied already :: " + rb.getString(var8.getMessage()), (Throwable)var8);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }
}
