package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.AuditReportHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.adssp.server.configuration.autoenrollment.datafetcher.DataProviderEnrollmentHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ProviderHandler {
   private static final Logger LOGGER = Logger.getLogger(ProviderHandler.class.getName());

   public static Long addSQAVerification(HttpServletRequest request) {
      Long verId = 0L;

      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPSQAVerification");
         setSQAVRow(request, r);
         obj.addRow(r);
         CommonUtil.getPersistence().add(obj);
         Row nR = obj.getRow("SSPSQAVerification");
         verId = (Long)nR.get("VERIFICATION_ID");
      } catch (Exception var5) {
         request.setAttribute("statusMessage", var5.getMessage());
         LOGGER.log(Level.SEVERE, " :: Exception in addSQAVerification :: " + var5.getMessage(), (Throwable)var5);
      }

      return verId;
   }

   public static void updateSQAVerification(Long verId, HttpServletRequest request) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSQAVerification", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPSQAVerification");
            setSQAVRow(request, r);
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, " :: Exception in updateSQAVerification :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void setSQAVRow(HttpServletRequest request, Row r) {
      String verName = request.getParameter("VERIFICATION_NAME");
      Long dsId = new Long(request.getParameter("DSID"));
      Long policyId = new Long(request.getParameter("POLICY_ID"));
      String query = request.getParameter("QUERY");
      Long importColumn = new Long(request.getParameter("IMPORT_COLUMNS"));
      Boolean overwrite = request.getParameter("OVERWRITE") != null;
      r.set("VERIFICATION_NAME", StrUtil.decodeURIComponent(verName));
      r.set("DSID", dsId);
      r.set("POLICY_ID", policyId);
      r.set("QUERY", query);
      r.set("COLUMN_FLAGS", importColumn);
      r.set("OVERWRITE", overwrite);
   }

   public static void deleteSQAVerification(Long verId) {
      try {
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verId, 0));
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, " :: Exception in deleteSQAVerification :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static Hashtable<String, ArrayList> fetchData(Long verId, Long policyId) throws Exception {
      try {
         Hashtable props = (Hashtable)DataProviderEnrollmentHandler.getSQAVerifications(verId).get(0);
         String dataSourceId = props.get("DSID").toString();
         String query = (String)props.get("QUERY");
         int importedColumns = ((Long)props.get("COLUMN_FLAGS")).intValue();
         JSONObject obj = new JSONObject();
         return DataProviderEnrollmentHandler.fetchData(dataSourceId, query, importedColumns, obj, policyId);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in fetchData :: " + var7.getMessage(), (Throwable)var7);
         throw new Exception("adssp.configuration.admin_tools.ext_dat_source.sqafetcher_invalid_query");
      }
   }

   public static ArrayList getDataSources(Long dsId) {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(new Table("DataSource"));
         Criteria c = new Criteria(Column.getColumn("DataSource", "DSNAME"), "default", 1);
         if (dsId != null) {
            c = c.and(new Criteria(Column.getColumn("DataSource", "DSID"), dsId, 0));
         }

         sq.setCriteria(c);
         sq.addJoin(new Join(new Table("DataSource"), new Table("DBAdapter"), new String[]{"DSID"}, new String[]{"DSID"}, 1));
         sq.addJoin(new Join(new Table("DataSource"), new Table("DBConnector"), new String[]{"DSID"}, new String[]{"DSID"}, 1));
         sq.addSelectColumn(Column.getColumn("DataSource", "DSID"));
         sq.addSelectColumn(Column.getColumn("DataSource", "DSNAME"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "DBSERVER"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "HOSTNAME"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "PORT"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "DBNAME"));
         sq.addSelectColumn(Column.getColumn("DBConnector", "DOMAINNAME"));
         sq.addSelectColumn(Column.getColumn("DBAdapter", "USERNAME"));
         sq.addSelectColumn(Column.getColumn("DBAdapter", "URL"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Hashtable dsProps = new Hashtable();
            dsProps.put("DSID", (Long)dataSet.getValue("DSID"));
            dsProps.put("DSNAME", (String)dataSet.getValue("DSNAME"));
            dsProps.put("DBSERVER", (String)dataSet.getValue("DBSERVER"));
            dsProps.put("HOSTNAME", (String)dataSet.getValue("HOSTNAME"));
            dsProps.put("PORT", (String)dataSet.getValue("PORT"));
            dsProps.put("DBNAME", (String)dataSet.getValue("DBNAME"));
            dsProps.put("USERNAME", (String)dataSet.getValue("USERNAME"));
            String domainName = (String)dataSet.getValue("DOMAINNAME");
            String authType = "SQL";
            String url = (String)dataSet.getValue("URL");
            if (url.contains("encrypt=")) {
               dsProps.put("SSL_CONNECTION", "TRUE");
            }

            if (domainName != null && !domainName.equals("")) {
               dsProps.put("DOMAINNAME", domainName);
               authType = "WIN";
            }

            if (((String)dataSet.getValue("DBSERVER")).equalsIgnoreCase("ORACLE")) {
               if (url.contains("jdbc:oracle:thin:@//")) {
                  authType = "SERVICE";
               } else {
                  authType = "SID";
               }
            }

            dsProps.put("AUTHEN_TYPE", authType);
            list.add(dsProps);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, " :: Exception in getDataSources :: " + var14.getMessage(), (Throwable)var14);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static Hashtable getImportColumn(int importValue) {
      Hashtable hash = new Hashtable();
      hash.put("question", AuditReportHandler.isFilterEnabled(1L, importValue));
      hash.put("answer", AuditReportHandler.isFilterEnabled(2L, importValue));
      hash.put("mobile", AuditReportHandler.isFilterEnabled(4L, importValue));
      hash.put("mail", AuditReportHandler.isFilterEnabled(8L, importValue));
      hash.put("googleauth secret key", AuditReportHandler.isFilterEnabled(32L, importValue));
      hash.put("microsoftauth secret key", AuditReportHandler.isFilterEnabled(64L, importValue));
      hash.put("zohooneauth secret key", AuditReportHandler.isFilterEnabled(128L, importValue));
      hash.put("customtotp secret key", AuditReportHandler.isFilterEnabled(256L, importValue));
      return hash;
   }
}
