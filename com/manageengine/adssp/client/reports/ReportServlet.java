package com.manageengine.adssp.client.reports;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.audit.MFAAuditConstants.MigrationProcessStatus;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.audit.MFATrustReportHandler;
import com.manageengine.adssp.server.reports.enrollment.EnrollmentReportHandler;
import com.manageengine.adssp.server.reports.export.ReportExportUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.IOException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportServlet {
   private static volatile ReportServlet instance = null;
   private static Logger logger = Logger.getLogger(ReportServlet.class.getName());

   public static ReportServlet getInstance() {
      if (instance == null) {
         synchronized (ReportServlet.class) {
            if (instance == null) {
               instance = new ReportServlet();
            }
         }
      }

      return instance;
   }

   private ReportServlet() {
   }

   public void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         JSONObject returnObj = ReportHandler.getReportData(request, response);
         CommonUtil.setResponsePlainText(request, response, returnObj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "::Exception message::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public void deleteMFATrust(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         JSONObject responseObj = MFATrustReportHandler.deleteMFATrustData(request, response);
         CommonUtil.setResponsePlainText(request, response, responseObj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, " Exception in deleteMFATrust :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public void setReportOus(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();

      try {
         int reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject domainOUList = new JSONObject(request.getParameter("DOMAIN_SELECTED_OUs"));
         Iterator<String> keys = domainOUList.keys();

         while (keys.hasNext()) {
            if (!PrivilegeAuthorizer.isAuthorizedDomain(keys.next())) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }
         }

         boolean inheritChildOus = Boolean.parseBoolean(request.getParameter("INHERIT_CHILD_OUS"));
         ReportHandler.updateUserVsReportOUMapping(loginId, reportId, domainOUList, inheritChildOus);
         status.put("sSTATUS", "SUCCESS");
      } catch (IllegalArgumentException var9) {
         status.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var9.getMessage(), (Throwable)var9);
      } catch (ADSSPException var10) {
         status.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
         logger.log(Level.SEVERE, "::Exception message::", (Throwable)var10);
      } catch (Exception var11) {
         status.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var11.getMessage(), (Throwable)var11);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status.toString());
   }

   public void printableView(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         request.getRequestDispatcher("/jsp/reports/PrintableView.jsp").forward(request, response);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "::Exception message::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public void getPreviousAttempts(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONArray returnObj = ReportHandler.getPreviousAttempts(request, response);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "::Exception message::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public void saveExportSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusObj = new JSONObject();
      JSONObject exportSettings = new JSONObject();

      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         List reportList = ReportUtil.getReportList(new Long[]{1L, 2L, 3L, 5L, 4L});
         if (!PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ReportUtil.parseExportSettings(request, reportId, exportSettings);
         ReportExportUtil.setExportSettings(exportSettings);
         statusObj.put("sSTATUS", "adssp.reports.export_save_success");
      } catch (Exception var7) {
         statusObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
      }

      CommonUtil.setResponsePlainText(request, response, statusObj);
   }

   public void mailReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusObj = new JSONObject();

      try {
         int reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         List reportList = ReportUtil.getReportList(new Long[]{1L, 2L, 3L, 5L, 4L});
         if (!PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)
            || reportId != 111 && !ReportHandler.isAuthroizedDomainForExport(domainName, reportId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (!ADSSPRoleHandler.isAdminUser(AuthUtil.getUserCredential().getLoginId()) && FileUtil.isUNCFilePath(request.getParameter("STORAGE_PATH"))) {
            throw new ADSSPException("adssp.reports.schedule_reports.storage_path.unc_storage_path");
         }

         statusObj.put("sSTATUS", ReportHandler.sendReportMail(request, response));
      } catch (ADSSPException var7) {
         logger.log(Level.SEVERE, "::Exception message in mailReport::" + var7.getMessage(), (Throwable)var7);
         statusObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         statusObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message in mailReport::" + var8.getMessage(), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusObj.toString());
   }

   public void exportReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         String uniqueGenId = request.getParameter("UNIQUE_GENERATION_ID");
         List reportList = ReportUtil.getReportList(new Long[]{1L, 2L, 3L, 5L, 4L});
         if (!PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)
            || reportId != 111
               && (reportId != 110 || domainName != null || uniqueGenId == null)
               && !ReportHandler.isAuthroizedDomainForExport(domainName, reportId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ReportHandler.exportReport(request, response);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
      }
   }

   public void getReportFilterOptions(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long colId = Long.parseLong(request.getParameter("COLUMN_ID"));
         responseObj.put("FILTER_OPTIONS", ReportHandler.getColumnDataFilterOptions(request, colId));
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception message::" + var5.getMessage(), (Throwable)var5);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void removeReportOus(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();

      try {
         boolean removeAll = false;
         String toBeRemoveOUDN = "";
         String domainName = request.getParameter("SELECTED_DOMAIN");
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (request.getParameter("REMOVE_ALL_OUS") != null) {
            removeAll = Boolean.parseBoolean(request.getParameter("REMOVE_ALL_OUS"));
         }

         if (request.getParameter("DOMAIN_REMOVED_OU") != null) {
            JSONObject domainOUList = new JSONObject(request.getParameter("DOMAIN_REMOVED_OU"));
            toBeRemoveOUDN = domainOUList.optString("DISTINGUISHED_NAME", "");
         }

         try {
            ReportHandler.removeUserVsReportOUMapping(loginId, reportId, domainName, toBeRemoveOUDN, removeAll);
            int selectedOusCount = Integer.parseInt(request.getParameter("SELECTED_OUS_COUNT"));
            if (removeAll || selectedOusCount == 0) {
               ReportHandler.updateReportOUInheritMapping(loginId, (long)reportId.intValue(), domainName, true);
            }

            status.put("sSTATUS", "SUCCESS");
         } catch (IllegalArgumentException var10) {
            status.put("eSTATUS", "adssp.common.text.unexpected_error");
            logger.log(Level.SEVERE, "::Exception message::" + var10.getMessage(), (Throwable)var10);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "::Exception message::" + var11.getMessage(), (Throwable)var11);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status.toString());
   }

   public void generateSampleCSV(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      String disenrollAttribute = request.getParameter("DISENROLL_ATTRIBUTE");

      try {
         if (!StringUtil.isEmpty(disenrollAttribute)) {
            String path = EnrollmentReportHandler.generateDisenrollSampleCsv(disenrollAttribute);
            responseObject.put("CSV_PATH", request.getContextPath() + path);
         }
      } catch (Exception var6) {
         responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getCustomizeColumns(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         ArrayList viewList = ReportAttributeHandler.getInstance().getViewColumn(reportId, domainName);
         ArrayList nonVisibleList = ReportAttributeHandler.getInstance().getEditColumn(reportId, viewList, domainName);
         responseObject.put("SELECTED_COLUMNS", viewList);
         responseObject.put("AVAILABLE_COLUMNS", nonVisibleList);
      } catch (Exception var8) {
         responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var8.getMessage(), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setCustomizeColumns(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         JSONArray selectedColumns = new JSONArray(request.getParameter("SELECTED_COLUMNS"));
         if (!com.manageengine.adssp.server.reports.ReportAttributeHandler.getInstance().saveCustomizeColumns(reportId, selectedColumns)) {
            throw new Exception("adssp.common.text.unexpected_error");
         }

         responseObject.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var6) {
         responseObject.put("eSTATUS", var6.getMessage());
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void disEnrollOfflineDevices(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultData = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      HttpSession session = request.getSession(false);
      ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
      ArrayList actions = TechnicianUtil.getActionIdsOfRoles(adsspRoles);
      boolean allowDisEnroll = ADSSPRoleHandler.isDefaultAdmin() || actions.contains(TechnicianHandler.DISENROLL_OFFLINE_USER_ACTION);
      String domainName = request.getParameter("DOMAIN_NAME");

      try {
         if (!allowDisEnroll || !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ArrayList<String> userArray = session.getAttribute("SELECTED_USERS") != null ? (ArrayList)session.getAttribute("SELECTED_USERS") : null;
         if (userArray != null) {
            OfflineMFAHandler.disEnrollDevices(userArray, domainName);
            resultData.put("sSTATUS", "adssp.reports.offlinemfa.disenroll.success.statmsg");
            long currentTimeMillis = System.currentTimeMillis();
            String dateTime = TimeZoneUtil.getPresentDateTime(new JSONObject(), null);
            JSONObject jsonLog = new JSONObject();
            jsonLog.put("DOMAIN_NAME", domainName);
            jsonLog.put("DISENROLLED_OFFLINE_ENROLLMENT_COUNT", userArray.size());
            jsonLog.put("ACTION_NAME", rb.getString("adssp.reports.offline_enroll_rep.disenroll.audit.disenroll_action"));
            jsonLog.put("TIME", currentTimeMillis);
            jsonLog.put("DATE_TIME", dateTime);
            jsonLog.put("STATUS", rb.getString("adssp.reports.offlinemfa.disenroll.success.statmsg"));
            LogForwarderAPI.getInstance().sendMessage(jsonLog);
         } else {
            logger.log(Level.SEVERE, "ReportServlet :: disEnrollDevices : no data selected to disenroll");
         }
      } catch (Exception var18) {
         resultData.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "ReportServlet :: disEnrollDevices : Exception - ", (Throwable)var18);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, resultData.toString());
      }
   }

   public void disEnrollFIDOCredentials(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) throws Exception {
      JSONObject resultData = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      HttpSession session = httpServletRequest.getSession(false);
      String domainName = httpServletRequest.getParameter("DOMAIN_NAME");
      ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
      ArrayList actions = TechnicianUtil.getActionIdsOfRoles(adsspRoles);
      boolean isDefaultAdmin = ADSSPRoleHandler.isDefaultAdmin();
      boolean isAuthorizedDomain = ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())
         || PrivilegeAuthorizer.isAuthorizedDomain(domainName);
      boolean isActionAllowed = isDefaultAdmin || actions.contains(TechnicianHandler.DISENROLL_FIDO_CREDENTIALS_ACTION);
      JSONObject authIdProps = MFAConfigurationHandler.getAuthenticatorDetails();
      JSONObject disEnrollData = new JSONObject();
      disEnrollData.put("MFA_ENROLLMENT_AUDIT_TYPE_ID", MFAAudit.getMFAAuditTypeId("DisEnroll"));
      disEnrollData.put("MFA_ENROLLMENT_MODULE_ID", MFAAudit.getMFAEnrollmentModuleId("ADMIN_DISENROLLMENT", MFAAudit.getMFAAccessEndPointID("PRODUCT")));
      disEnrollData.put("MFA_ENROLLMENT_ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId("Desktop"));
      disEnrollData.put("USER_AGENT", httpServletRequest.getHeader("User-Agent"));
      disEnrollData.put("IP_ADDRESS", httpServletRequest.getRemoteHost());
      disEnrollData.put("HOST", httpServletRequest.getRemoteHost());
      disEnrollData.put("INITIATED_BY", AuthUtil.getUserCredential().getLoginName());
      disEnrollData.put("INITIATER_DOMAIN_NAME", AuthUtil.getUserCredential().getDomainName());
      new ArrayList();
      int maximumRecordLimit = 100;

      try {
         if (!isActionAllowed || !isAuthorizedDomain) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ArrayList<String> selectedCredentials = session.getAttribute("SELECTED_USERS") != null ? (ArrayList)session.getAttribute("SELECTED_USERS") : null;
         if (selectedCredentials != null && selectedCredentials.size() < maximumRecordLimit) {
            String[] credentialsToDelete = selectedCredentials.toArray(new String[selectedCredentials.size()]);
            SelectQuery selectQueryForUserEnrollmentIds = new SelectQueryImpl(Table.getTable("SSPFIDOUserEnrollment"));
            selectQueryForUserEnrollmentIds.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollment", "USER_ENROLLMENT_ID"));
            Join fidoUsertoAaaLoginJoin = new Join(
               Table.getTable("SSPFIDOUserEnrollment"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2
            );
            selectQueryForUserEnrollmentIds.addJoin(fidoUsertoAaaLoginJoin);
            Join userAndCredentialJoin = new Join(
               "SSPFIDOUserEnrollment", "SSPFIDOUserEnrollmentVsCredential", new String[]{"USER_ENROLLMENT_ID"}, new String[]{"USER_ENROLLMENT_ID"}, 2
            );
            selectQueryForUserEnrollmentIds.addJoin(userAndCredentialJoin);
            Criteria criteriaForCredentialIds = new Criteria(
               Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), credentialsToDelete, 8, false
            );
            selectQueryForUserEnrollmentIds.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"));
            boolean checkPermission = false;
            if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
               Criteria dCriteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 1);
               dCriteria = dCriteria.or(new Criteria(Column.getColumn("AaaLogin", "NAME"), AuthUtil.getUserCredential().getLoginName(), 0));
               selectQueryForUserEnrollmentIds.setCriteria(criteriaForCredentialIds.and(dCriteria));
               checkPermission = true;
            } else if (ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId()) && CommonUtil.isADSSPDomain(domainName)) {
               Criteria dCriteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), "ADSelfService Plus Authentication", 0);
               dCriteria = dCriteria.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), TechnicianUtil.getDefaultAdminName(), 0))
                  .or(new Criteria(Column.getColumn("AaaLogin", "NAME"), AuthUtil.getUserCredential().getLoginName(), 0));
               selectQueryForUserEnrollmentIds.setCriteria(criteriaForCredentialIds.and(dCriteria));
               checkPermission = true;
            } else if (ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId()) && !CommonUtil.isADSSPDomain(domainName)) {
               Criteria dCriteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), "ADSelfService Plus Authentication", 0);
               selectQueryForUserEnrollmentIds.setCriteria(criteriaForCredentialIds.and(dCriteria));
               checkPermission = true;
            }

            if (checkPermission) {
               DataObject userEnrollmentDataObj1 = DBUtil.getPersistenceLite().get(selectQueryForUserEnrollmentIds);
               if (!userEnrollmentDataObj1.isEmpty()) {
                  throw new ADSSPException("adssp.login.permission_denied_contact_admin");
               }
            }

            credentialsToDelete = selectedCredentials.toArray(new String[selectedCredentials.size()]);
            selectQueryForUserEnrollmentIds.setCriteria(
               new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), credentialsToDelete, 8, false)
            );
            DataObject userEnrollmentDataObj = DBUtil.getPersistenceLite().get(selectQueryForUserEnrollmentIds);
            List<Long> userEnrollmentIds = new ArrayList<>();
            if (!userEnrollmentDataObj.isEmpty()) {
               Iterator iterator = userEnrollmentDataObj.getRows("SSPFIDOUserEnrollment");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  userEnrollmentIds.add((Long)row.get("USER_ENROLLMENT_ID"));
               }
            }

            DeleteQuery deleteQueryForDisenrollCredentials = new DeleteQueryImpl("SSPFIDOUserEnrollmentVsCredential");
            Criteria criteriaForDisenrollCredentials = new Criteria(
               Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), credentialsToDelete, 8, false
            );
            deleteQueryForDisenrollCredentials.setCriteria(criteriaForDisenrollCredentials);
            DBUtil.getPersistence(new boolean[0]).delete(deleteQueryForDisenrollCredentials);
            SelectQuery selectQueryFIDOEnrolledUser = new SelectQueryImpl(Table.getTable("SSPFIDOUserEnrollmentVsCredential"));
            selectQueryFIDOEnrolledUser.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"));
            selectQueryFIDOEnrolledUser.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"));
            Criteria criteriaForFIDOEnrolledUser = new Criteria(
               Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"),
               userEnrollmentIds.toArray(new Long[userEnrollmentIds.size()]),
               8,
               false
            );
            selectQueryFIDOEnrolledUser.setCriteria(criteriaForFIDOEnrolledUser);
            DataObject enrolledUserEnrollmentDataObj = DBUtil.getPersistenceLite().get(selectQueryFIDOEnrolledUser);
            List<Long> enrolledUserenrollmentIds = new ArrayList<>();
            if (!enrolledUserEnrollmentDataObj.isEmpty()) {
               Iterator iterator = enrolledUserEnrollmentDataObj.getRows("SSPFIDOUserEnrollmentVsCredential");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  enrolledUserenrollmentIds.add((Long)row.get("USER_ENROLLMENT_ID"));
               }
            }

            List<Long> unEnrolledUserEnrollmentIds = new ArrayList<>();

            for (Long id : userEnrollmentIds) {
               if (!enrolledUserenrollmentIds.contains(id)) {
                  unEnrolledUserEnrollmentIds.add(id);
               }
            }

            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
            selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            Join join = new Join("AaaLogin", "SSPFIDOUserEnrollment", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
            selectQuery.addJoin(join);
            if (unEnrolledUserEnrollmentIds.size() > 0) {
               Criteria criteria = new Criteria(
                  Column.getColumn("SSPFIDOUserEnrollment", "USER_ENROLLMENT_ID"),
                  unEnrolledUserEnrollmentIds.toArray(new Long[unEnrolledUserEnrollmentIds.size()]),
                  8,
                  false
               );
               selectQuery.setCriteria(criteria);
               DerivedColumn loginIds = new DerivedColumn("LOGIN_ID", selectQuery);
               loginIds.setDataType("BIGINT");
               EnrollmentReportHandler.updateDisEnrollmentValue(1048576L, "SSPUserPropertyMap", "ENROLLMENT_TYPE", loginIds);
               selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
               DataSet dataSet = null;
               RelationalAPI relationalAPI = RelationalAPI.getInstance();
               Connection con = null;

               try {
                  con = relationalAPI.getConnection();
                  dataSet = relationalAPI.executeQuery(selectQuery, con);

                  while (dataSet.next()) {
                     String disEnrollUserName = dataSet.getAsString("NAME");
                     MFAAudit.addMFAEnrollmentAudit(
                        disEnrollUserName,
                        domainName,
                        disEnrollData.optString("INITIATED_BY"),
                        disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                        disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                        disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                        disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                        MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                        authIdProps.getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID)).optString("AUTHENTICATOR_DISPLAY_NAME"),
                        System.currentTimeMillis(),
                        disEnrollData.optString("IP_ADDRESS"),
                        disEnrollData.optString("HOST"),
                        disEnrollData.optString("USER_AGENT"),
                        1,
                        "adssp.common.text.success"
                     );
                  }
               } catch (Exception var54) {
                  logger.log(Level.SEVERE, "Exceptio while get Fido disenroll user names for audit", (Throwable)var54);
                  throw new ADSSPException(var54.getMessage());
               } finally {
                  com.manageengine.ads.fw.util.CommonUtil.closeSilently(new AutoCloseable[]{dataSet, con});
               }
            }

            resultData.put("sSTATUS", "adssp.common.text.success_deleted");
            session.setAttribute("SELECTED_USERS", new ArrayList());
            JSONObject jsonLog = new JSONObject();
            jsonLog.put("DOMAIN_NAME", domainName);
            jsonLog.put("DISENROLLED_CREDENTIAL_ENROLLMENT_COUNT", credentialsToDelete.length);
            jsonLog.put("ACTION_NAME", rb.getString("adssp.reports.fido.disenroll_audit_action"));
            jsonLog.put("TIME", System.currentTimeMillis());
            jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(new JSONObject(), null));
            jsonLog.put("STATUS", rb.getString("adssp.reports.fido.disenroll_audit_action_statmsg"));
            LogForwarderAPI.getInstance().sendMessage(jsonLog);
         } else {
            logger.log(Level.SEVERE, "ReportServlet :: disenrollCredentials : no data selected to disenroll");
         }
      } catch (ADSSPException var56) {
         resultData.put("eSTATUS", var56.getMessage());
         logger.log(Level.SEVERE, "ReportServlet :: disEnrollFIDOCredentials : Exception - ", (Throwable)var56);
      } catch (Exception var57) {
         resultData.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "ReportServlet :: disEnrollFIDOCredentials : Exception - ", (Throwable)var57);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(httpServletResponse, resultData.toString());
      }
   }

   public void migrateIDVFReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject resultData = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);

      try {
         if (MigrationProcessStatus.YET_TO_START.getStatusMessage().equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE"))) {
            MigrationProcessStatus migrationStatus = MFAAudit.startMigration();
            logger.log(Level.INFO, "Migration Initiated Status : " + migrationStatus.getStatusMessage());
            resultData.put("sSTATUS", "adssp.reports.audit_report.migration.process.initiated");
         } else {
            resultData.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
         }
      } catch (Exception var9) {
         resultData.put(
            "eSTATUS",
            "adssp.reports.audit_report.migration.process.already_in_process".equalsIgnoreCase(var9.getMessage())
               ? var9.getMessage()
               : "adssp.common.text.unexpected_error"
         );
         logger.log(Level.SEVERE, "Exception in migrateNow method ", (Throwable)var9);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, resultData.toString());
      }
   }
}
