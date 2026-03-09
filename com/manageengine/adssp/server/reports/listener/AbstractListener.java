package com.manageengine.adssp.server.reports.listener;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.admin.RestrictUsersHandler;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchQueue;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportTaskInterface;
import com.manageengine.adssp.server.reports.export.JRDesignUtil;
import com.manageengine.adssp.server.reports.export.ReportExportUtil;
import com.manageengine.adssp.server.reports.export.ReportExporter;
import com.manageengine.adssp.server.reports.export.ReportJRDataSource;
import com.manageengine.adssp.server.reports.util.PasswordAgeUtil;
import com.manageengine.adssp.server.selfservice.GroupSubscriptionHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserAccountControlUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.io.PrintWriter;
import java.net.URLDecoder;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import net.sf.jasperreports.engine.JRElement;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignElement;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.xml.JRXmlLoader;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class AbstractListener implements NativeListener, ReportTaskInterface {
   public static final int ADS_GROUP_TYPE_GLOBAL_GROUP = 2;
   public static final int ADS_GROUP_TYPE_DOMAIN_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_UNIVERSAL_GROUP = 8;
   public static final int ADS_GROUP_TYPE_SECURITY_ENABLED = Integer.MIN_VALUE;
   private static final Logger REPORT_LOGGER = Logger.getLogger(AbstractListener.class.getName());
   boolean data_available = true;
   protected Integer reportId = null;
   protected Long generationId = null;
   protected Long loginId = 1L;
   protected PrintWriter out = null;
   protected boolean isCompleted = true;
   protected boolean continueAction = true;
   protected boolean isGinaAction = false;
   protected boolean isRestrictedUserReport = false;
   protected boolean dontInheritChildOus = false;
   protected long sleepMillis = 700L;
   private ArrayList updateList = null;
   protected DirectorySearchQueue queue = null;
   protected String baseTableName = null;
   protected String resultTableName = null;
   protected String reportTableName = null;
   public String domainName = null;
   protected String onClickText = null;
   protected ArrayList guidList = null;
   protected Hashtable customAttribDataTypeMap = null;
   protected String desc = "";
   protected boolean updateDetails = true;
   protected String noOfObjects = "unlimited";
   protected String stepNoOfDays = "";
   protected ArrayList toBeExecutedAttributeList = null;
   ArrayList tableNames = null;
   protected String title = "Active Directory Reports";
   protected Long categoryId = new Long(1003L);
   protected String tableKey = "OBJECT_GUID";
   protected String attrKey = "objectGUID";
   protected String attrKey2 = "objectGUID";
   protected int updatedCount = 0;
   protected int totalCount = 0;
   protected String errorMessage = null;
   protected int status = 0;
   private static char[] spec = new char[]{'\\', '\'', '&'};
   protected ADSSPResourceBundle rb = null;

   protected abstract void doAction(String var1, Long var2, String var3, ArrayList var4, NativeListener var5) throws Exception;

   public AbstractListener() {
      this.updateList = new ArrayList();
      this.guidList = new ArrayList();
      this.customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
   }

   public void getDescription() {
      this.desc = this.rb.getString("adssp.reports.common.text.report_generated");
   }

   protected void checkAttributeList(ArrayList attributeList) {
      if (attributeList.contains("pwdLastSet")) {
         if (!attributeList.contains("userAccountControl")) {
            attributeList.add("userAccountControl");
         }

         if (!attributeList.contains("msDS-ResultantPSO")) {
            attributeList.add("msDS-ResultantPSO");
         }
      }
   }

   public Long getCategoryId() {
      return this.categoryId;
   }

   public String getReportTitle() {
      return this.title;
   }

   protected void updateOutList() {
      if (this.updateList.size() > 0) {
         REPORT_LOGGER.log(Level.INFO, "REPORT UPDATE COUNTS : " + this.updateList.size());

         for (int i = 0; i < this.updateList.size() && i < 24; i++) {
            this.out.write((String)this.updateList.get(i));
            this.out.flush();
         }

         this.updateList.clear();
      }
   }

   @Override
   public void init(Row r) {
      this.queue = new DirectorySearchQueue();
      this.rb = ResourceBundleMgr.getInstance().getBundle();
      this.baseTableName = (String)r.get("BASE_TABLE_NAME");
      this.resultTableName = (String)r.get("RESULT_TABLE_NAME");
      this.reportId = (Integer)r.get("REPORT_ID");
      this.onClickText = (String)r.get("ONCLICK_TEXT");
      this.title = this.rb.getString((String)r.get("REPORT_NAME"));
      this.isRestrictedUserReport = RestrictUsersHandler.accountType.containsKey(this.reportId.toString()) && !this.reportId.equals(308);
      this.initTableDetails();
   }

   @Override
   public void shutDownQueue() {
      this.queue.shutDown();
   }

   public void init(HttpServletRequest request, Row r) {
      REPORT_LOGGER.log(Level.INFO, "REPORT QUEUE INITIALIZATION... ");
      this.queue = new DirectorySearchQueue();
      this.rb = ResourceBundleMgr.getInstance().getBundle(request);
      this.baseTableName = (String)r.get("BASE_TABLE_NAME");
      this.resultTableName = (String)r.get("RESULT_TABLE_NAME");
      this.reportId = (Integer)r.get("REPORT_ID");
      this.onClickText = (String)r.get("ONCLICK_TEXT");
      this.title = this.rb.getString((String)r.get("REPORT_NAME"));
      this.setGenerationId(request);
      this.isRestrictedUserReport = RestrictUsersHandler.accountType.containsKey(this.reportId.toString()) && !this.reportId.equals(308);
      this.initTableDetails();
   }

   public Hashtable getQueueProps() {
      Hashtable tableProps = new Hashtable();
      tableProps.put("generationId", this.generationId);
      tableProps.put("resultHandling", "add");
      return tableProps;
   }

   public void setGenerationId(HttpServletRequest request) {
      HttpSession session = request.getSession();
      this.loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      String generationIdStr = request.getParameter("GENERATION_ID");
      REPORT_LOGGER.log(Level.INFO, "Generation Id Str : " + generationIdStr);
      if (generationIdStr != null && !generationIdStr.equalsIgnoreCase("null") && !"".equals(generationIdStr)) {
         try {
            this.generationId = Long.parseLong(generationIdStr);
         } catch (Exception var5) {
            REPORT_LOGGER.log(Level.SEVERE, "Exception in setGenerationId", (Throwable)var5);
            this.generationId = null;
         }
      } else {
         String domains = request.getParameter("DOMAIN_NAME");
         if (domains == null || domains.equalsIgnoreCase("")) {
            domains = DomainHandler.getDefaultDomain(this.loginId);
         }

         if (domains != null) {
            this.generationId = ReportHandler.getRecentlyGeneratedReports(domains, this.reportId, this.loginId);
         } else {
            this.generationId = ReportHandler.getRecentlyGeneratedReports(this.reportId, this.loginId);
         }

         REPORT_LOGGER.log(Level.INFO, "Recently Generated Id : " + this.generationId);
      }
   }

   public void setGenerationId(Long id) {
      this.generationId = id;
   }

   public void setInputParams(HttpServletRequest request, JSONObject bean) {
   }

   public void setWriter(PrintWriter o) {
      this.out = o;
   }

   @Override
   public Long getGenerationId() {
      return this.generationId;
   }

   @Override
   public ArrayList getGuidList() {
      return this.guidList;
   }

   public String getResultTableName() {
      return this.resultTableName;
   }

   public ArrayList getContainerList(HttpServletRequest request, JSONObject requestObj) throws JSONException {
      ArrayList list = new ArrayList();
      String[] domains = request.getParameterValues("DOMAINS");
      JSONObject domainOUList = requestObj.optJSONObject("domainOUList");
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      ArrayList ous = (ArrayList)aaaDetails.get("OUs");

      for (int i = 0; domains != null && i < domains.length; i++) {
         boolean inheritChildOus = !requestObj.has("DONT_INHERIT_OUS") || !requestObj.optBoolean("DONT_INHERIT_OUS");
         ArrayList ouList = domainOUList != null && domainOUList.has(domains[i])
            ? (
               inheritChildOus
                  ? OUUtil.getParentOUs((JSONArray)domainOUList.get(domains[i]))
                  : (ArrayList)JSONUtil.convertJSONArrayToList(domainOUList.optJSONArray(domains[i]))
            )
            : null;
         if (ouList != null && ouList.size() != 0) {
            list.addAll(ouList);
         } else if (ous != null && ous.size() > 0) {
            list.addAll(ous);
         } else {
            list.add(domains[i]);
         }
      }

      return list;
   }

   public ArrayList getDBCustomizedValues(String columnName, String ldapName, Properties prop) {
      ArrayList values = (ArrayList)prop.get(ldapName);
      ArrayList ret = new ArrayList();
      if (values != null && values.size() != 0) {
         if (ldapName.equalsIgnoreCase("objectclass") || ldapName.equalsIgnoreCase("directReports")) {
            ret.add(values.get(values.size() - 1));
         } else if (columnName.equalsIgnoreCase("PASSWORD_STATUS")) {
            Long longObj = new Long((String)values.get(0));
            String str = "adssp.reports.adreport.status.active";
            if (longObj != 0L) {
               long timeInMillis = PasswordAgeUtil.getTimeForPwdProp(longObj);
               long maxPwdAgeInMillis = CustomPolicyUtil.getMaxPwdAge((ArrayList)prop.get("msDS-ResultantPSO"), this.domainName);
               ArrayList controlValues = (ArrayList)prop.get("userAccountControl");
               Integer obj = new Integer((String)controlValues.get(0));
               int val = obj;
               if ((val & 65536) == 65536) {
                  str = "adssp.reports.adreport.status.never_expires";
               } else if (maxPwdAgeInMillis != 0L) {
                  Long pwdExpDateInMillis = timeInMillis + maxPwdAgeInMillis;
                  str = PasswordAgeUtil.getNoOfDaysToExpire(pwdExpDateInMillis);
                  if (str.equalsIgnoreCase("-1")) {
                     str = "adssp.reports.adreport.status.expired";
                  } else if (str.equalsIgnoreCase("0")) {
                     str = "adssp.reports.adreport.status.expires_today";
                  } else {
                     str = "adssp.reports.adreport.status.active";
                  }
               }
            }

            ret.add(str);
         } else if (columnName.equalsIgnoreCase("ACCOUNT_STATUS")) {
            Integer obj = new Integer((String)values.get(0));
            int val = obj;
            ret.add(UserAccountControlUtil.getAccountStatus(val));
         } else if (columnName.equalsIgnoreCase("SMARTCARD_USER")) {
            Integer obj = new Integer((String)values.get(0));
            int val = obj;
            ret.add(UserAccountControlUtil.getSmartcardStatus(val));
         } else if (columnName.equalsIgnoreCase("GROUP_TYPE")) {
            String bitwtype = (String)values.get(0);
            int bitopt = Integer.parseInt(bitwtype);
            if ((bitopt & -2147483648) == Integer.MIN_VALUE) {
               ret.add("adssp.common.text.security");
            } else {
               ret.add("adssp.reports.adreport.status.distribution");
            }
         } else if (columnName.equalsIgnoreCase("GROUP_SCOPE")) {
            String bitws = (String)values.get(0);
            int bitops = Integer.parseInt(bitws);
            if ((bitops & 2) == 2) {
               ret.add("adssp.reports.adreport.status.global");
            } else if ((bitops & 4) == 4) {
               ret.add("adssp.reports.adreport.status.domainLocal");
            } else if ((bitops & 8) == 8) {
               ret.add("adssp.reports.adreport.status.universal");
            }
         } else if (columnName.equalsIgnoreCase("DOMAIN_NAME")) {
            ret.add(this.domainName);
         } else if (columnName.equalsIgnoreCase("OU_NAME")) {
            String ouName = StringUtil.getOUName((String)values.get(0));
            if (ouName != null && !ouName.equals("")) {
               ret.add(ouName);
            } else {
               ret.add("-");
            }
         } else if (ReportAttributeHandler.dateTypeLDAPAttrSet.contains(columnName) || ldapName.equalsIgnoreCase("accountExpires")) {
            long l;
            try {
               l = Long.parseLong((String)values.get(0));
               if (ldapName.equalsIgnoreCase("accountExpires") && l >= 5223372036854775807L) {
                  l = 0L;
               }
            } catch (Exception var18) {
               REPORT_LOGGER.log(Level.SEVERE, "Exception in getDBCustomizedValues", (Throwable)var18);
               l = System.currentTimeMillis();
            }

            ret.add(new Long(l));
         } else if (columnName.equalsIgnoreCase("PASSWORD_EXPIRY_DATE")) {
            Long longObj = new Long((String)values.get(0));
            long timeInMillis = 0L;
            if (longObj != 0L) {
               timeInMillis = PasswordAgeUtil.getTimeForPwdProp(longObj);
               long maxPwdAgeInMillis = CustomPolicyUtil.getMaxPwdAge((ArrayList)prop.get("msDS-ResultantPSO"), this.domainName);
               ArrayList controlValues = (ArrayList)prop.get("userAccountControl");
               Integer obj = new Integer((String)controlValues.get(0));
               int val = obj;
               if (maxPwdAgeInMillis != 0L && (val & 65536) != 65536) {
                  timeInMillis += maxPwdAgeInMillis;
               } else {
                  timeInMillis = 0L;
               }
            }

            ret.add(new Long(timeInMillis));
         } else if (columnName.equalsIgnoreCase("DAYS_TO_EXPIRE_PASSWORD")) {
            Long longObj = new Long((String)values.get(0));
            long maxPwdAgeInMillis = 0L;
            String str = "adssp.reports.adreport.status.NA";
            if (longObj != 0L) {
               long timeInMillis = PasswordAgeUtil.getTimeForPwdProp(longObj);
               maxPwdAgeInMillis = CustomPolicyUtil.getMaxPwdAge((ArrayList)prop.get("msDS-ResultantPSO"), this.domainName);
               ArrayList controlValues = (ArrayList)prop.get("userAccountControl");
               Integer obj = new Integer((String)controlValues.get(0));
               int val = obj;
               long millisToExpire = 0L;
               if (maxPwdAgeInMillis != 0L && (val & 65536) != 65536) {
                  Long pwdExpDateInMillis = timeInMillis + maxPwdAgeInMillis;
                  str = PasswordAgeUtil.getNoOfDaysToExpire(pwdExpDateInMillis);
               } else {
                  maxPwdAgeInMillis = 0L;
               }
            }

            ret.add(str);
         } else if (columnName.equalsIgnoreCase("DAYS_SINCE_PASSWORD_SET")) {
            Long longObj = new Long((String)values.get(0));
            String str = "adssp.reports.adreport.status.NA";
            long noDays = 0L;
            if (longObj != 0L) {
               long l = PasswordAgeUtil.getNoOfDays(longObj);
               str = String.valueOf(l);
               if (l == 0L) {
                  str = "adssp.reports.adreport.status.today";
               }
            }

            ret.add(str);
         } else if (ldapName.equalsIgnoreCase("member")) {
            for (int j = 0; j < values.size(); j++) {
               Properties p = (Properties)values.get(j);
               String cn = p.getProperty("cn");
               if (columnName.equalsIgnoreCase("MEMBERS")) {
                  String dn = p.getProperty("distinguishedName");
                  String ouName = StringUtil.getCanonicalName(dn, 1);
                  if (ouName != null && !ouName.equals("")) {
                     ret.add(cn + "[" + ouName + "]");
                  } else {
                     ret.add(cn + "[ Users ]");
                  }
               } else if (columnName.equalsIgnoreCase("DISPLAY_MEMBERS")) {
                  ret.add(cn);
               } else if (columnName.equalsIgnoreCase("GROUP_MEMBER_OBJECTGUID")) {
                  String guid = p.getProperty("objectGUID");
                  ret.add(guid);
               }
            }
         } else if (ldapName.equalsIgnoreCase("msDS-PSOApplied")) {
            String psoApplied = "";

            for (int i = 0; i < values.size(); i++) {
               if (i != 0) {
                  psoApplied = psoApplied + ",";
               }

               psoApplied = psoApplied + StringUtil.getCNFromDN((String)values.get(i));
            }

            ret.add(psoApplied);
         } else {
            ret = values;
         }
      } else {
         if (ReportAttributeHandler.dateTypeLDAPAttrSet.contains(columnName)) {
            ret.add(new Long(0L));
            return ret;
         }

         if (!columnName.equalsIgnoreCase("DOMAIN_NAME")) {
            return null;
         }

         ret.add(this.domainName);
      }

      return ret;
   }

   protected String getDynamicUpdateValues(Integer attributeId, Object obj) {
      String ret = this.getUICustomizedValues(attributeId, obj);
      if (attributeId != 1021 && attributeId != 2012 && attributeId != 3014 && attributeId != 2011 && attributeId != 1037) {
         String s = obj.toString();

         for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);

            for (int j = 0; j < spec.length; j++) {
               if (c == spec[j]) {
                  return "-";
               }
            }
         }
      } else {
         ret = "-";
      }

      return ret;
   }

   public String getUICustomizedValues(Integer attributeId, Object obj) {
      return this.getUICustomizedValues(attributeId, obj, null, "");
   }

   public String getUICustomizedValues(Integer attributeId, Object obj, JSONObject requestObj, String ldapName) {
      String value = null;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      value = obj.toString();
      if (requestObj != null) {
         if ((
               attributeId == 1040
                  || attributeId == 1039
                  || attributeId == 1031
                  || attributeId == 1029
                  || attributeId == 1035
                  || attributeId == 1030
                  || attributeId == 1033
                  || attributeId == 1044
                  || attributeId == 2008
                  || attributeId == 2009
                  || attributeId == 3011
                  || attributeId == 3012
                  || attributeId == 3019
                  || attributeId == 5039
                  || attributeId == 5040
                  || attributeId == 6023
                  || attributeId == 6024
                  || attributeId == 8005
                  || attributeId == 8006
                  || attributeId == 1022
                  || attributeId == 9054
                  || attributeId == 9056
                  || attributeId == 9057
                  || attributeId == 1169
            )
            && !value.equals("0")) {
            value = TimeZoneUtil.getTimeInCustomFormat(TimeZoneUtil.getDateFromFileTime(Long.parseLong(value)), requestObj);
         } else if (attributeId == 1150) {
            if (!value.equals("0")) {
               value = TimeZoneUtil.getTimeInCustomFormat(Long.parseLong(value), requestObj);
            } else {
               value = "adssp.reports.adreport.status.NA";
            }
         } else if ("DATETIME".equals((String)this.customAttribDataTypeMap.get(ldapName.toLowerCase()))
            && !value.equals("-")
            && attributeId != 1151
            && attributeId != 1152) {
            if (value.matches("[0-9]+")) {
               value = ReportAttributeHandler.getCustomAttribDate(ldapName, value, requestObj, rb);
            }

            if (value == null) {
               value = "-";
            }
         }
      }

      if (attributeId == 1151) {
         if (value.equals("0")) {
            value = "adssp.reports.adreport.status.expires_today";
         } else if (value.equals("-1")) {
            value = "adssp.reports.adreport.status.expired";
         }
      }

      if (ldapName.equals("accountExpires") && value.equals("0")) {
         value = "adssp.reports.adreport.status.never_expires";
      }

      return rb.getString(value);
   }

   public void addRow(Properties prop, String guid, Hashtable tableRowMap, Hashtable relationalTableRowMap) {
      new ArrayList();

      for (int i = 0; i < this.tableNames.size(); i++) {
         String tableName = (String)this.tableNames.get(i);
         ArrayList attributeList = ReportAttributeHandler.getInstance().getAttributes(tableName, this.reportId);
         ArrayList rowList = new ArrayList();
         Row r = null;
         Integer relationalType = null;
         ArrayList multipleTableRowList = new ArrayList();

         for (int j = 0; j < attributeList.size(); j++) {
            Properties p = (Properties)attributeList.get(j);
            String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
            String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
            relationalType = (Integer)p.get("RELATIONAL_TYPE");
            if (this.toBeExecutedAttributeList == null || this.toBeExecutedAttributeList.contains(ldapName)) {
               ArrayList values = this.getDBCustomizedValues(columnName, ldapName, prop);
               if (relationalType.equals(new Integer(1))) {
                  if (values != null && !values.isEmpty()) {
                     for (int k = 0; k < values.size(); k++) {
                        String value = (String)values.get(k);
                        Row r1 = null;
                        if (multipleTableRowList.size() > k) {
                           r1 = (Row)multipleTableRowList.get(k);
                        } else {
                           r1 = new Row(tableName);
                           multipleTableRowList.add(k, r1);
                        }

                        r1.set(columnName, value);
                        r1.set(this.tableKey, guid);
                     }
                  } else {
                     if (r == null) {
                        r = new Row(tableName);
                     }

                     r.set(columnName, "-");
                  }
               } else if (values != null && !values.isEmpty()) {
                  if (r == null) {
                     r = new Row(tableName);
                  }

                  r.set(columnName, values.get(0));
               } else {
                  if (r == null) {
                     r = new Row(tableName);
                  }

                  r.set(columnName, "PASSWORD_EXPIRY_DATE".equals(columnName) ? null : "-");
               }
            }
         }

         if (r != null) {
            r.set(this.tableKey, guid);
            rowList.add(r);
         }

         if (multipleTableRowList.size() > 0) {
            rowList.addAll(multipleTableRowList);
         }

         if (relationalType.equals(new Integer(0))) {
            tableRowMap.put(tableName, rowList);
         } else {
            relationalTableRowMap.put(tableName, rowList);
         }
      }
   }

   protected String getGuid(Properties prop) {
      String guid = null;
      ArrayList guids = (ArrayList)prop.get(this.attrKey);
      if (guids == null) {
         guids = (ArrayList)prop.get(this.attrKey2);
      }

      if (guids == null) {
         REPORT_LOGGER.log(Level.INFO, prop.toString());
         return null;
      } else {
         return (String)guids.get(0);
      }
   }

   public void addRow(Properties prop) {
      try {
         String guid = this.getGuid(prop);
         Criteria RUCrit = new Criteria(new Column("StaleAccountUsers", "OBJECT_GUID"), guid, 0);
         if (!DBUtil.isRowExist("StaleAccountUsers", RUCrit)) {
            if (guid == null) {
               REPORT_LOGGER.log(Level.INFO, "SID is NULL for the Properties : " + prop);
               return;
            }

            this.totalCount++;
            Hashtable tableRowMap = new Hashtable();
            Hashtable relationalTableRowMap = new Hashtable();
            this.addRow(prop, guid, tableRowMap, relationalTableRowMap);
            this.queue.addToQueue("user", guid, tableRowMap, relationalTableRowMap);
            if (this.isRestrictedUserReport && !this.guidList.contains(guid)) {
               this.guidList.add(guid);
            }

            this.updateUI();
            this.queue.checkForNextUpdate();
         }
      } catch (Exception var6) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in addRow", (Throwable)var6);
      }
   }

   protected String getDescription(String msg, Object day, String[] domainList, JSONObject dnDomainNameMap) {
      String description = "";

      try {
         String domains = "";
         if (domainList == null) {
            return "";
         }

         for (int i = 0; i < domainList.length; i++) {
            if (i != 0) {
               domains = domains + ", ";
            }

            String val = domainList[i];
            if (!val.equalsIgnoreCase("")) {
               domains = domains + dnDomainNameMap.optString(val, null);
            }
         }

         if (day != null) {
            description = MessageFormat.format(this.rb.getString(msg), day, domains);
            if (description.indexOf("%days%") != -1) {
               description = description.replace("%days%", String.valueOf(day));
            }
         } else {
            description = MessageFormat.format(this.rb.getString(msg), domains);
         }

         if (description.indexOf("%domainName%") != -1) {
            description = description.replace("%domainName%", domains);
         }
      } catch (Exception var9) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getDescription", (Throwable)var9);
      }

      return description;
   }

   public void start(Integer reportId, HttpServletRequest request, JSONObject requestObj) {
      try {
         HttpSession session = request.getSession();
         this.loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (!this.isCompleted) {
            return;
         }

         this.isCompleted = false;
         this.continueAction = true;
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", request.getParameter("DOMAIN_NAME"));
         reportProps.put("DESCRIPTION", this.title + "_" + this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         ArrayList attributeList = this.getAttributeList();
         this.desc = "";
         this.status = 1;
         this.domainName = request.getParameter("DOMAIN_NAME");
         if (requestObj.has("DONT_INHERIT_OUS") && requestObj.getBoolean("DONT_INHERIT_OUS")) {
            this.dontInheritChildOus = true;
         }

         this.start(attributeList, request, requestObj);
      } catch (Exception var7) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in start", (Throwable)var7);
      }
   }

   public ArrayList getAttributeList() {
      ArrayList attributeList = new ArrayList();
      ArrayList tableNames = ReportAttributeHandler.getInstance().getTableNames(this.reportId);

      for (int i = 0; i < tableNames.size(); i++) {
         ArrayList l = ReportAttributeHandler.getInstance().getAttributes((String)tableNames.get(i), this.reportId);

         for (int j = 0; j < l.size(); j++) {
            Properties p = (Properties)l.get(j);
            String attrName = (String)p.get("ATTRIB_LDAP_NAME");
            if (!attributeList.contains(attrName)) {
               attributeList.add(p.get("ATTRIB_LDAP_NAME"));
            }
         }
      }

      if (!attributeList.contains("objectGUID")) {
         attributeList.add("objectGUID");
      }

      if (!attributeList.contains("objectSID")) {
         attributeList.add("objectSID");
      }

      return attributeList;
   }

   protected void updateQueue() {
      if (this.updateDetails) {
         while (!this.queue.isCompleted()) {
            try {
               Thread.sleep(100L);
            } catch (Exception var2) {
               REPORT_LOGGER.log(Level.SEVERE, "Exception in updateQueue", (Throwable)var2);
            }
         }
      }
   }

   protected void completedAction() {
      if (this.updateDetails) {
         REPORT_LOGGER.log(Level.INFO, "Receiving Completed Action");
         this.updateQueue();
         REPORT_LOGGER.log(Level.INFO, "Updating Completed Action");
         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         Hashtable params = new Hashtable();
         params.put("STEPDays", this.stepNoOfDays);
         ReportHandler.updateReportParams(params, this.generationId);
      }

      this.isCompleted = true;
   }

   public void stop(HttpServletRequest request) {
      REPORT_LOGGER.log(Level.INFO, "Receiving Stop Action");
      this.continueAction = false;

      while (!this.isCompleted) {
         try {
            Thread.sleep(100L);
         } catch (Exception var3) {
            REPORT_LOGGER.log(Level.SEVERE, "Exception in stop", (Throwable)var3);
         }
      }
   }

   public boolean isCompleted() {
      return !this.continueAction;
   }

   public boolean isCompletedAction() {
      return this.isCompleted;
   }

   public int getUpdatedCount() {
      return this.updatedCount;
   }

   protected void setClientButtons(boolean flag) {
      if (this.out != null) {
         this.out.write("<script> setClientButtons(" + flag + "); </script>");
         this.out.flush();
      }
   }

   public void controlUI(PrintWriter o) {
      if (!this.isCompleted) {
         this.out = o;
         boolean actionSet = false;

         while (!this.isCompleted && this.continueAction) {
            try {
               if (this.continueAction && !this.out.checkError() && !actionSet) {
                  this.setClientButtons(true);
                  actionSet = true;
               }

               Thread.sleep(this.sleepMillis);
               if (this.sleepMillis == 700L) {
                  this.sleepMillis = 200L;
               }
            } catch (Exception var5) {
               REPORT_LOGGER.log(Level.SEVERE, "Exception in controlUI", (Throwable)var5);
               this.out.write("<b> Error Occured : " + var5.getMessage() + " </b>");
            }
         }

         REPORT_LOGGER.log(Level.INFO, "continueAction :" + this.continueAction + " isCompleted : " + this.isCompleted);
         boolean check = true;

         try {
            if (this.out == null || this.out.checkError() || !this.isCompleted) {
               check = false;
            }
         } catch (Exception var6) {
            REPORT_LOGGER.log(Level.SEVERE, "Exception in controlUI", (Throwable)var6);
            check = false;
         }
      }
   }

   public void setReportRows(HttpServletRequest request, JSONObject requestObj, ArrayList attributelist, String action) throws JSONException {
      ArrayList tableNames = new ArrayList();
      Criteria crit = this.getColumnSearchCriteria(request, requestObj, attributelist, tableNames);
      if ("true".equalsIgnoreCase(requestObj.optString("EXCLUDE_DISABLED_USER", "false"))) {
         if (!tableNames.contains("ADSMUserGeneralDetails")) {
            tableNames.add("ADSMUserGeneralDetails");
         }

         Criteria excludeDisabledUserCrit = new Criteria(new Column("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1);
         crit = crit != null ? crit.and(excludeDisabledUserCrit) : excludeDisabledUserCrit;
      }

      if ("true".equalsIgnoreCase(requestObj.optString("EXCLUDE_SMARTCARD_USER", "false"))) {
         if (!tableNames.contains("ADSMUserGeneralDetails")) {
            tableNames.add("ADSMUserGeneralDetails");
         }

         Criteria excludeSmartcardUserCrit = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1);
         crit = crit != null ? crit.and(excludeSmartcardUserCrit) : excludeSmartcardUserCrit;
      }

      SelectQuery sq = this.getCountSQ(crit, tableNames);
      Integer count = DBUtil.getCount(sq);
      REPORT_LOGGER.log(Level.INFO, "REPORT COUNT : " + count);
      if (count != null && count != 0) {
         Integer fromIndex = requestObj.optInt("FROM_INDEX");
         Integer range = requestObj.optInt("RANGE");
         Integer attributeId = requestObj.optInt("SORT_COLUMN_ATTRIB_ID", -1);
         if (attributeId == null || attributeId.equals(new Integer(-1))) {
            attributeId = this.getDefaultSortingProp(attributelist);
         }

         Boolean sortAscending = requestObj.optBoolean("IS_ASCENDING", true);
         if (action.equalsIgnoreCase("showList") || action.equalsIgnoreCase("RestrictShowList")) {
            Properties attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
            if (attributeProp == null) {
               attributeId = this.getDefaultSortingProp(attributelist);
               attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
            }

            Hashtable multipleValuesSids = new Hashtable();
            ArrayList list = this.getRows(
               attributelist, attributeProp, sortAscending, fromIndex, range, multipleValuesSids, crit, new JSONObject(), requestObj, null
            );
            ReportHandler.getMultipleValues(attributelist, multipleValuesSids, this.tableKey);
            this.getCustomizedMultipleValues(multipleValuesSids);
            request.setAttribute("multipleValuesSids", multipleValuesSids);
            request.setAttribute("RESULT", list);
         }

         requestObj.put("ATTRIBUTE_ID", attributeId);
         if (sortAscending) {
            request.setAttribute("sortImage", "images/sortdown.gif");
         } else {
            request.setAttribute("sortImage", "images/sortup.gif");
         }

         request.setAttribute("RECORDS_COUNT", count);
      } else if (this.errorMessage != null) {
         if (this.errorMessage.equals("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
            request.setAttribute("errorMsg", "adssp.custom.error.text_admin_credentials_incorrect");
         } else {
            request.setAttribute("errorMsg", this.errorMessage);
         }
      } else if (this.status != 0) {
         request.setAttribute("errorMsg", "adssp.reports.common.text.no_reports");
      }
   }

   private SelectQuery getCountSQ(Criteria c, ArrayList tableNames) {
      SelectQuery sq = null;

      try {
         Column countColumn = new Column(null, "*");
         Criteria crit = new Criteria(new Column(this.resultTableName, "REPORT_GENERATION_ID"), this.generationId, 0);
         if (c != null) {
            crit = crit.and(c);
         }

         sq = new SelectQueryImpl(new Table(this.resultTableName));
         sq.addSelectColumn(countColumn.count());
         sq.setCriteria(crit);

         for (int i = 0; i < tableNames.size(); i++) {
            String tableName = (String)tableNames.get(i);
            Join join = new Join(new Table(this.resultTableName), new Table(tableName), new String[]{this.tableKey}, new String[]{this.tableKey}, 2);
            sq.addJoin(join);
         }
      } catch (Exception var9) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getCountSQ", (Throwable)var9);
      }

      return sq;
   }

   public Criteria getColumnSearchCriteria(HttpServletRequest request, JSONObject requestObj, ArrayList attributeList, ArrayList tableNames) {
      Criteria crit = null;

      try {
         String searchString = requestObj.optString("SEARCH_CRITERIA", "");

         for (int i = 0; i < attributeList.size(); i++) {
            Properties p = (Properties)attributeList.get(i);
            Integer id = (Integer)p.get("ATTRIB_ID");
            String val = this.getSearchString(searchString, id);
            String columnName = p.getProperty("ATTRIB_COLUMN_NAME");
            if (columnName.equals("ACCOUNT_STATUS") && val != null && !val.equalsIgnoreCase("")) {
               String i18Key = null;
               SelectQuery sq = new SelectQueryImpl(new Table("ADSMUserGeneralDetails"));
               sq.addSelectColumn(new Column("ADSMUserGeneralDetails", "ACCOUNT_STATUS"));
               sq.setDistinct(true);
               Connection con = null;
               DataSet ds = null;

               try {
                  ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                  con = RelationalAPI.getInstance().getConnection();
                  ds = RelationalAPI.getInstance().executeQuery(sq, con);

                  while (ds.next()) {
                     String accountStatusValue = (String)ds.getValue("ACCOUNT_STATUS");
                     if (accountStatusValue != null && StringUtils.containsIgnoreCase(rb.getString(accountStatusValue), val)) {
                        i18Key = ds.getValue("ACCOUNT_STATUS").toString();
                        break;
                     }
                  }

                  val = i18Key != null ? i18Key : " ";
               } finally {
                  DBUtil.closeQuietly(con, ds);
               }
            }

            if (val != null && !val.equalsIgnoreCase("")) {
               int len = val.length();
               if (val.charAt(0) == '*' && val.charAt(len - 1) == '*') {
                  val = "*" + QueryUtil.mickeyCriteriaEscape(val) + "*";
               } else if (val.charAt(len - 1) == '*') {
                  val = QueryUtil.mickeyCriteriaEscape(val) + "*";
               } else if (val.charAt(0) == '*') {
                  val = "*" + QueryUtil.mickeyCriteriaEscape(val);
               } else {
                  val = "*" + QueryUtil.mickeyCriteriaEscape(val) + "*";
               }

               String tableName = p.getProperty("TABLE_NAME");
               if (crit == null) {
                  crit = new Criteria(Column.getColumn(tableName, columnName), val, 2, false);
               } else {
                  crit = crit.and(new Criteria(Column.getColumn(tableName, columnName), val, 2, false));
               }

               if (!tableNames.contains(tableName)) {
                  tableNames.add(tableName);
               }
            }
         }
      } catch (Exception var22) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getColumnSearchCriteria", (Throwable)var22);
      }

      return crit;
   }

   public String getSearchString(String searchString, Integer id) {
      String val = "";
      int index = searchString.indexOf("SEARCH_" + id + "=");
      if (index != -1) {
         if (searchString.indexOf("||", index) != -1) {
            val = searchString.substring(searchString.indexOf("=", index) + 1, searchString.indexOf("||", index));
         } else {
            val = searchString.substring(searchString.indexOf("=", index) + 1);
         }
      }

      return URLDecoder.decode(val);
   }

   public void getCustomizedMultipleValues(Hashtable multipleValuesSids) {
      Enumeration e = multipleValuesSids.keys();

      while (e.hasMoreElements()) {
         String guid = (String)e.nextElement();
         Hashtable colVsValues = (Hashtable)multipleValuesSids.get(guid);
         Enumeration e1 = colVsValues.keys();

         while (e1.hasMoreElements()) {
            Integer attributeId = (Integer)e1.nextElement();
            ArrayList values = (ArrayList)colVsValues.get(attributeId);
            colVsValues.put(attributeId, values);
         }
      }
   }

   public Integer getDefaultSortingProp(ArrayList list) {
      Integer id = null;

      try {
         JSONObject defSortObj = this.getDefaultSortingObj(list);
         id = defSortObj.getInt("ATTRIB_ID");
      } catch (Exception var4) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getDefaultSortingProp", (Throwable)var4);
      }

      return id;
   }

   public JSONObject getDefaultSortingObj(ArrayList list) {
      JSONObject defSortObj = new JSONObject();

      try {
         for (int i = 0; i < list.size(); i++) {
            Properties p = (Properties)list.get(i);
            String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
            String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
            if (this.reportId == 2 || this.reportId == 3) {
               defSortObj.put("ATTRIB_ID", this.getDefaultSortingProp(list, "PASSWORD_EXPIRY_DATE"));
               defSortObj.put("ATTRIB_LDAP_NAME", ldapName);
               defSortObj.put("ATTRIB_COLUMN_NAME", columnName);
               break;
            }

            if (!ldapName.equalsIgnoreCase("memberOf") && !ldapName.equalsIgnoreCase("member") && !ldapName.equalsIgnoreCase("logonHours")) {
               defSortObj.put("ATTRIB_ID", (Integer)p.get("ATTRIB_ID"));
               defSortObj.put("ATTRIB_LDAP_NAME", ldapName);
               defSortObj.put("ATTRIB_COLUMN_NAME", columnName);
               break;
            }
         }
      } catch (Exception var7) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getDefaultSortingObj", (Throwable)var7);
      }

      return defSortObj;
   }

   public Integer getDefaultSortingProp(ArrayList list, String sortColumn) {
      Integer id = null;
      Integer defaultId = null;

      for (int i = 0; i < list.size(); i++) {
         Properties p = (Properties)list.get(i);
         String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
         String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
         id = (Integer)p.get("ATTRIB_ID");
         if (defaultId == null) {
            defaultId = id;
         }

         if (!ldapName.equalsIgnoreCase("memberOf") && !ldapName.equalsIgnoreCase("member") && !ldapName.equalsIgnoreCase("logonHours")) {
            if (columnName.equalsIgnoreCase(sortColumn)) {
               break;
            }

            id = defaultId;
         }
      }

      return id;
   }

   @Override
   public Boolean exportSSPReports(JSONObject props) {
      return ReportExportUtil.exportSSPReports(props);
   }

   @Override
   public Boolean exportReport(
      int reportId, Long generationId, Long scheduleId, Long loginId, ReportTaskInterface listener, JSONObject props, Hashtable deliveryStatus
   ) {
      Boolean export = true;
      this.setGenerationId(generationId);

      try {
         export = ReportExportUtil.exportReport(reportId, loginId, generationId, listener, scheduleId, props, deliveryStatus);
      } catch (JSONException var10) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in exportReport", (Throwable)var10);
      }

      return export;
   }

   public void exportReport(
      String reportFileName,
      String reportType,
      ArrayList attributelist,
      Map inputParams,
      HttpServletRequest request,
      HttpServletResponse response,
      String reportList
   ) {
      try {
         HttpSession session = request.getSession();
         JSONObject reportBean = (JSONObject)session.getAttribute("REPORT_BEAN");
         String reportIdStr = request.getParameter("REPORT_ID");
         Integer reportId = Integer.parseInt(reportIdStr);
         if (reportId > 300 && reportId < 310 && reportId != 306) {
            reportBean = (JSONObject)session.getAttribute("RESTRICTED_BEAN");
         }

         Integer attributeId = (Integer)reportBean.get("ATTRIBUTE_ID");
         String ascending = (String)reportBean.get("IS_ASCENDING");
         Properties attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
         Hashtable multipleValuesSids = new Hashtable();
         ArrayList tableNames = new ArrayList();
         Criteria crit = null;
         new ArrayList();
         crit = this.getColumnSearchCriteria(request, reportBean, attributelist, tableNames);
         if ("true".equalsIgnoreCase(reportBean.optString("EXCLUDE_DISABLED_USER", "false"))) {
            Criteria excludeDisabledUserCrit = new Criteria(new Column("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1);
            if (crit != null) {
               crit = crit.and(excludeDisabledUserCrit);
            } else {
               crit = excludeDisabledUserCrit;
            }
         }

         if ("true".equalsIgnoreCase(reportBean.optString("EXCLUDE_SMARTCARD_USER", "false"))) {
            Criteria excludeSmartcardUserCrit = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1);
            if (crit != null) {
               crit = crit.and(excludeSmartcardUserCrit);
            } else {
               crit = excludeSmartcardUserCrit;
            }
         }

         ArrayList list = this.getRows(
            attributelist, attributeProp, Boolean.valueOf(ascending), -1, -1, multipleValuesSids, crit, new JSONObject().put("FILE_FORMAT", reportType)
         );
         ReportHandler.getMultipleValues(attributelist, multipleValuesSids, this.tableKey);
         this.getCustomizedMultipleValues(multipleValuesSids);
         ReportJRDataSource dataSource = new ReportJRDataSource(list, multipleValuesSids);
         if (dataSource != null) {
            this.data_available = false;
         }

         JasperDesign jasperDesign = JRXmlLoader.load(reportFileName);
         reportFileName = "ADSSPReport";
         if (request.getAttribute("reportFileName") != null) {
            reportFileName = ((String)request.getAttribute("reportFileName")).replaceAll(" ", "_");
         }

         request.setAttribute("reportFileName", reportFileName);
         if (reportType.toLowerCase().indexOf("xls") != -1 || reportType.toLowerCase().indexOf("csv") != -1) {
            JRDesignBand titleBand = (JRDesignBand)jasperDesign.getTitle();
            JRElement[] elements = titleBand.getElements();

            for (int i = 0; i < elements.length; i++) {
               titleBand.removeElement((JRDesignElement)elements[i]);
            }

            titleBand.setHeight(0);
            JRDesignBand pageHeaderBand = (JRDesignBand)jasperDesign.getPageHeader();
            JRElement[] elements1 = pageHeaderBand.getElements();

            for (int i = 0; i < elements1.length; i++) {
               pageHeaderBand.removeElement((JRDesignElement)elements1[i]);
            }

            pageHeaderBand.setHeight(0);
            JRDesignBand pageFooterBand = (JRDesignBand)jasperDesign.getPageFooter();
            JRElement[] elements2 = pageFooterBand.getElements();

            for (int i = 0; i < elements2.length; i++) {
               pageFooterBand.removeElement((JRDesignElement)elements2[i]);
            }

            pageFooterBand.setHeight(0);
            inputParams.put("IS_IGNORE_PAGINATION", Boolean.TRUE);
         } else if (reportType.toLowerCase().indexOf("html") != -1 || reportType.toLowerCase().indexOf("pdf") != -1) {
            inputParams.put("IS_IGNORE_PAGINATION", Boolean.FALSE);
         }

         JRDesignBand headerBand = (JRDesignBand)jasperDesign.getColumnHeader();
         JRDesignBand detailBand = (JRDesignBand)jasperDesign.getDetail();
         Hashtable columnWidths = JRDesignUtil.calculateWidth(attributelist, list, multipleValuesSids, reportType, request);
         JRDesignUtil.fillBand(columnWidths, jasperDesign, headerBand, detailBand, attributelist, reportType);
         JasperReport jasperReport = JasperCompileManager.compileReport(jasperDesign);
         JasperPrint print = null;

         try {
            inputParams.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
            inputParams.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
            Locale locale = ResourceBundleMgr.getInstance().getBundle(request).getLocale();
            inputParams.put("reportLan", locale.getLanguage());
            inputParams.put("title", "true".equals(reportList) ? this.title : "");
            inputParams.put("domainNameHeader", this.rb.getString("adssp.common.text.domain_name"));
            inputParams.put("domainName", request.getParameter("DOMAIN_NAME"));
            print = JasperFillManager.fillReport(jasperReport, inputParams, dataSource);
         } catch (Exception var28) {
            REPORT_LOGGER.log(Level.SEVERE, "Exception in exportReport", (Throwable)var28);
            REPORT_LOGGER.log(Level.INFO, "Input Params After Filling " + inputParams);
            return;
         }

         if (request.getAttribute("STORAGE_PATH") != null) {
            String dir = (String)request.getAttribute("STORAGE_PATH");
            ReportExportUtil.exportAs(reportType, print, reportFileName, null, dir);
         } else if (reportType.toLowerCase().indexOf("pdf") != -1) {
            response.reset();
            ReportExporter.getInstance().exportAsPdf(print, reportFileName, response, request);
         } else if (reportType.toLowerCase().indexOf("jpg") != -1) {
            ReportExporter.getInstance().exportAsJpeg(print, reportFileName, response);
         } else if (reportType.toLowerCase().indexOf("html") != -1) {
            REPORT_LOGGER.log(Level.INFO, "The reportFileName in abs exportreport is : " + reportFileName);
            boolean isPrintableView = Boolean.parseBoolean(request.getParameter("PRINTABLE_VIEW"));
            ReportExporter.getInstance().exportAsHtml(print, reportFileName, response, request.getSession(), isPrintableView);
         } else if (reportType.toLowerCase().indexOf("xlsx") != -1) {
            ReportExporter.getInstance().exportAsXlsx(print, reportFileName, response);
         } else if (reportType.toLowerCase().indexOf("xls") != -1) {
            ReportExporter.getInstance().exportAsXls(print, reportFileName, response);
         } else if (reportType.toLowerCase().indexOf("csv") != -1) {
            ReportExporter.getInstance().exportAsCsv(print, reportFileName, response);
         } else {
            REPORT_LOGGER.log(Level.INFO, "Invalid Report Type");
         }
      } catch (Exception var29) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in exportReport", (Throwable)var29);
      }
   }

   public ArrayList getRows(
      ArrayList attributeList,
      Properties attributeProp,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Hashtable multipleValuesSids,
      Criteria crit,
      JSONObject schedulerProps
   ) {
      return this.getRows(
         this.generationId,
         this.resultTableName,
         attributeList,
         attributeProp,
         ascending,
         startIndex,
         numOfObjects,
         multipleValuesSids,
         crit,
         schedulerProps,
         null,
         schedulerProps.optString("FILE_FORMAT", "-")
      );
   }

   public ArrayList getRows(
      ArrayList attributeList,
      Properties attributeProp,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Hashtable multipleValuesSids,
      Criteria crit,
      JSONObject schedulerProps,
      JSONObject requestObj,
      String exportType
   ) {
      return this.getRows(
         this.generationId,
         this.resultTableName,
         attributeList,
         attributeProp,
         ascending,
         startIndex,
         numOfObjects,
         multipleValuesSids,
         crit,
         schedulerProps,
         requestObj,
         exportType
      );
   }

   public ArrayList getRows(
      Long generationId,
      String tableName,
      ArrayList attributeList,
      Properties attributeProp,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Hashtable multipleValuesSids,
      Criteria crit,
      JSONObject schedulerProps,
      JSONObject requestObj,
      String exportType
   ) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList resultList = null;

      try {
         ArrayList selectColumnList = new ArrayList();
         Table baseTable = new Table(tableName);
         SelectQuery query = new SelectQueryImpl(baseTable);
         ArrayList tableNames = new ArrayList();
         boolean relationalTypePresent = false;

         for (int i = 0; i < attributeList.size(); i++) {
            Properties attributeProperties = (Properties)attributeList.get(i);
            Integer relationalType = (Integer)attributeProperties.get("RELATIONAL_TYPE");
            if (relationalType.equals(new Integer(1))) {
               relationalTypePresent = true;
            } else {
               String table = attributeProperties.getProperty("TABLE_NAME");
               Column column = new Column(table, attributeProperties.getProperty("ATTRIB_COLUMN_NAME"));
               if (!column.getColumnName().equalsIgnoreCase("OBJECT_GUID")) {
                  selectColumnList.add(column);
               }

               if (!tableNames.contains(table)) {
                  tableNames.add(table);
               }
            }
         }

         ArrayList onClickTextAttributeList = this.getOnClickTextAttributes();

         for (int ix = 0; onClickTextAttributeList != null && ix < onClickTextAttributeList.size(); ix++) {
            Properties p = (Properties)onClickTextAttributeList.get(ix);
            String tablex = p.getProperty("TABLE_NAME");
            String columnName = p.getProperty("ATTRIB_COLUMN_NAME");
            Column columnx = new Column(tablex, columnName);
            selectColumnList.add(columnx);
            if (!tableNames.contains(tablex)) {
               tableNames.add(tablex);
            }
         }

         for (int ixx = 0; ixx < tableNames.size(); ixx++) {
            String tablex = (String)tableNames.get(ixx);
            Join join = new Join(baseTable, new Table(tablex), new String[]{this.tableKey}, new String[]{this.tableKey}, 1);
            query.addJoin(join);
         }

         if ("true".equals(schedulerProps.optString("NOTIFY_ENROLLED", "false"))) {
            Join loginJoin = new Join(
               new Table("ADSMUserGeneralDetails"),
               new Table("AAALogin"),
               new String[]{"SAM_ACCOUNT_NAME", "DOMAIN_NAME"},
               new String[]{"NAME", "DOMAINNAME"},
               2
            );
            Join enrollJoin = new Join(new Table("AAALogin"), new Table("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
            query.addJoin(loginJoin);
            query.addJoin(enrollJoin);
         }

         if ("true".equals(schedulerProps.optString("EXCLUDE_DISABLED_USERS", "false"))) {
            Criteria excludeDisabledUserCrit = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1);
            crit = crit != null ? crit.and(excludeDisabledUserCrit) : excludeDisabledUserCrit;
         }

         if ("true".equals(schedulerProps.optString("EXCLUDE_SMARTCARD_USERS", "false"))) {
            Criteria excludeSmartcardUserCrit = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1);
            crit = crit != null ? crit.and(excludeSmartcardUserCrit) : excludeSmartcardUserCrit;
         }

         query.addSelectColumns(selectColumnList);
         query.addSelectColumn(new Column(tableName, this.tableKey));
         Criteria generationCriteria = new Criteria(new Column(tableName, "REPORT_GENERATION_ID"), generationId, 0);
         if (crit != null) {
            generationCriteria = generationCriteria.and(crit);
         }

         query.setCriteria(generationCriteria);
         if (startIndex != -1 && !requestObj.optBoolean("IS_SELECT_ALL_ROWS", false)) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         if (attributeProp != null) {
            SortColumn sortcolumn = new SortColumn(
               new Column(attributeProp.getProperty("TABLE_NAME"), attributeProp.getProperty("ATTRIB_COLUMN_NAME")), ascending
            );
            query.addSortColumn(sortcolumn);
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         REPORT_LOGGER.log(Level.INFO, "The Query String : " + relationalAPI.getSelectSQL(query));
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);
         resultList = new ArrayList();

         while (dataSet.next()) {
            JSONObject resultTable = new JSONObject();
            resultTable.put("REPORT_TYPE", schedulerProps.optString("REPORT_TYPE", ""));
            this.fillResult(dataSet, resultTable, attributeList, requestObj);
            this.fillResult(dataSet, resultTable, onClickTextAttributeList, requestObj);
            String guid = (String)dataSet.getValue(selectColumnList.size() + 1);
            if (guid != null) {
               resultTable.put(this.tableKey, guid);
            }

            if (relationalTypePresent) {
               multipleValuesSids.put(guid, new Hashtable());
            }

            this.fillOnClickText(resultTable);
            CommonUtil.escapeFormulaInjectionInJson(resultTable, exportType);
            resultList.add(resultTable);
         }
      } catch (Exception var30) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getRows", (Throwable)var30);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return resultList;
   }

   private void fillResult(DataSet dataSet, JSONObject result, ArrayList attributeList, JSONObject requestObj) {
      try {
         for (int i = 0; attributeList != null && i < attributeList.size(); i++) {
            try {
               Properties attributeProperties = (Properties)attributeList.get(i);
               Integer relationalType = (Integer)attributeProperties.get("RELATIONAL_TYPE");
               if (!relationalType.equals(new Integer(1))) {
                  String columnName = attributeProperties.getProperty("ATTRIB_COLUMN_NAME");
                  String ldapName = attributeProperties.getProperty("ATTRIB_LDAP_NAME");
                  Integer attributeId = (Integer)attributeProperties.get("ATTRIB_ID");
                  if (dataSet.getValue(columnName) != null) {
                     Object obj = dataSet.getValue(columnName);
                     result.put(columnName, this.getUICustomizedValues(attributeId, obj, requestObj, ldapName));
                  } else {
                     result.put(columnName, "-");
                  }
               }
            } catch (Exception var12) {
               REPORT_LOGGER.log(Level.SEVERE, "Exception in fillResult", (Throwable)var12);
            }
         }

         Credential userCredential = AuthUtil.getUserCredential();
         if (userCredential != null && requestObj != null && requestObj.optLong("REPORT_ID") == 308L) {
            String loggedInUserName = userCredential.getLoginName();
            String loggedInDomainName = userCredential.getDomainName();
            String userDomainName = requestObj.getString("DOMAIN_NAME");
            if (loggedInUserName.equalsIgnoreCase(result.getString("SAM_ACCOUNT_NAME")) && loggedInDomainName.equalsIgnoreCase(userDomainName)) {
               result.put("RESTRICT_SELECTION", true);
            }
         }
      } catch (Exception var13) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in fillResult", (Throwable)var13);
      }
   }

   private ArrayList getOnClickTextAttributes() {
      if (this.onClickText != null && !this.onClickText.equalsIgnoreCase("")) {
         ArrayList list = new ArrayList();
         int from = 0;
         int index = -1;

         while ((index = this.onClickText.indexOf("{", from)) != -1) {
            from = this.onClickText.indexOf("}", index);
            String ids = this.onClickText.substring(index + 1, from);
            StringTokenizer token = new StringTokenizer(ids, ",");
            Properties p = new Properties();
            p.put("ATTRIB_ID", new Integer(token.nextToken()));
            p.put("TABLE_NAME", token.nextToken());
            p.put("ATTRIB_COLUMN_NAME", token.nextToken());
            p.put("RELATIONAL_TYPE", new Integer(0));
            list.add(p);
         }

         return list;
      } else {
         return null;
      }
   }

   private void fillOnClickText(JSONObject result) {
      try {
         if (this.onClickText == null || this.onClickText.equalsIgnoreCase("")) {
            return;
         }

         String s = "";
         int from = 0;

         int index;
         for (index = -1; (index = this.onClickText.indexOf("{", from)) != -1; from++) {
            s = s + this.onClickText.substring(from, index);
            from = this.onClickText.indexOf("}", index);
            String ids = this.onClickText.substring(index + 1, from);
            String id = ids.substring(0, ids.indexOf(","));
            String tmp = result.optString(id, null);
            s = s + StringUtil.scriptEscape(tmp);
         }

         s = s + this.onClickText.substring(from);
         result.put("ONCLICK_TEXT", s);
      } catch (Exception var8) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in fillOnClickText", (Throwable)var8);
      }
   }

   public void start(ArrayList attributeList, HttpServletRequest request, JSONObject requestObj) {
      try {
         HttpSession session = request.getSession();
         this.loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         String[] domainList = request.getParameterValues("DOMAINS");
         inputParams.put("domain", StringUtil.getStringFromArray(domainList));
         ArrayList containerList = this.getContainerList(request, requestObj);
         JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
         requestObj.put("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.common.text.report_generated", null, domainList, dnDomainNameMap);
         AbstractListener.Action action = new AbstractListener.Action(this.loginId, containerList, attributeList, this, dnDomainNameMap);
         action.start();
      } catch (Exception var10) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in start", (Throwable)var10);
      }
   }

   @Override
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         this.errorMessage = null;
         REPORT_LOGGER.log(Level.INFO, "Execute Task Started ");
         this.isCompleted = false;
         this.desc = MessageFormat.format(this.rb.getString("adssp.reports.common.text.report_generated"), dnDomainNameMap.get((String)containerList.get(0)));
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.optString((String)containerList.get(0), null));
         reportProps.put("DESCRIPTION", this.title + "_" + this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         if (inputs.has("DOMAIN_VS_DONT_INHERIT_OUS")) {
            JSONArray dontInheritedDomains = inputs.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS");
            String domainName = inputs.optString("DOMAIN_NAME", "");
            if (JSONUtil.hasObject(dontInheritedDomains, domainName)) {
               this.dontInheritChildOus = true;
            }
         }

         AbstractListener.Action action = new AbstractListener.Action(1L, containerList, this.getAttributeList(), this, dnDomainNameMap);
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var7) {
               REPORT_LOGGER.log(Level.SEVERE, "Exception in executeTask", (Throwable)var7);
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         REPORT_LOGGER.log(Level.INFO, "Execute Task Completed ");
      } catch (Exception var8) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in executeTask", (Throwable)var8);
      }
   }

   @Override
   public Integer getResultCount() {
      return this.errorMessage == null && this.resultTableName != null
         ? ReportHandler.getSIDReportCount(this.generationId, this.resultTableName)
         : new Integer(-1);
   }

   public Criteria getSIDCriteria(JSONObject bean) throws JSONException {
      return this.getSIDCriteria(bean, this.resultTableName);
   }

   public Criteria getSIDCriteria(JSONObject bean, String tableName) throws JSONException {
      Criteria crit = null;
      String selectAllUsers = (String)bean.get("selectAllUsers");
      ArrayList rejectedUsers = (ArrayList)bean.get("rejectedUsers");
      REPORT_LOGGER.log(Level.INFO, "SELECT ALL USERS : " + selectAllUsers);
      if (selectAllUsers.equals("false")) {
         ArrayList objectIdList = (ArrayList)bean.get("selectedUsers");
         String[] objectIds = new String[objectIdList.size()];

         for (int i = 0; i < objectIdList.size(); i++) {
            objectIds[i] = (String)objectIdList.get(i);
         }

         Column col = new Column(tableName, "OBJECT_GUID");
         crit = new Criteria(col, objectIds, 8);
      } else if (rejectedUsers.size() > 0) {
         String[] objectIds = new String[rejectedUsers.size()];

         for (int i = 0; i < rejectedUsers.size(); i++) {
            objectIds[i] = (String)rejectedUsers.get(i);
         }

         Column col = new Column(tableName, "OBJECT_GUID");
         crit = new Criteria(col, objectIds, 9);
      }

      REPORT_LOGGER.log(Level.INFO, "CRIT for SELECT ALL USERS : " + crit);
      return crit;
   }

   public ArrayList getReportAttributeList() {
      ArrayList attributeList = new ArrayList();
      ArrayList tableNames = ReportAttributeHandler.getInstance().getTableNames(this.reportId);

      for (int i = 0; i < tableNames.size(); i++) {
         ArrayList l = ReportAttributeHandler.getInstance().getAttributes((String)tableNames.get(i), this.reportId);

         for (int j = 0; j < l.size(); j++) {
            Properties p = (Properties)l.get(j);
            attributeList.add(p.get("ATTRIB_LDAP_NAME"));
         }
      }

      return attributeList;
   }

   @Override
   public String getErrorMessage() {
      return this.errorMessage;
   }

   public String getPropValue(Properties prop, String key) {
      String value = null;
      ArrayList values = (ArrayList)prop.get(key);
      return values == null ? null : (String)values.get(0);
   }

   public String getPrimaryGroupToken(String domainName, String groupDn) {
      Properties p = GroupUtil.getGroupPropsFromDN(groupDn, domainName, new String[]{"primaryGroupToken"});
      return (String)p.get("primaryGroupToken");
   }

   @Override
   public JSONObject getUserManagerProps(Integer reportId, Long generationId, String domainName, JSONObject props) {
      JSONObject notifyMgrProps = new JSONObject();

      try {
         Connection connection = null;
         DataSet dataSet = null;

         try {
            Table resultTable = Table.getTable("ADSMUserReportResult");
            SelectQuery query = new SelectQueryImpl(resultTable);
            Join join = new Join(resultTable, Table.getTable("ADSMUserGeneralDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
            Join join1 = new Join(
               Table.getTable("ADSMUserGeneralDetails"),
               Table.getTable("AaaLogin"),
               new String[]{"SAM_ACCOUNT_NAME", "DOMAIN_NAME"},
               new String[]{"NAME", "DOMAINNAME"},
               1
            );
            query.addJoin(join);
            query.addJoin(join1);
            if (props != null && "true".equals(props.optString("NOTIFY_ENROLLED", "false"))) {
               Join join2 = new Join(
                  Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2
               );
               query.addJoin(join2);
            }

            query.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "DISPLAY_NAME"));
            query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"));
            query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
            query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "MANAGER"));
            query.addSortColumn(new SortColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"), true));
            Criteria cri = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0);
            if (props != null && "true".equals(props.optString("EXCLUDE_DISABLED_USERS", "false"))) {
               cri = cri.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1));
            }

            if (props != null && "true".equals(props.optString("EXCLUDE_SMARTCARD_USERS", "false"))) {
               cri = cri.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1));
            }

            query.setCriteria(cri);
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(query, connection);
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            String actionName = "adssp.reports.audit_report.notification_delivery_report.mail_to_manager_account_expiration_schedule";

            while (dataSet.next()) {
               String displayName = (String)dataSet.getValue("DISPLAY_NAME");
               String manager = (String)dataSet.getValue("MANAGER");
               String objectGuid = (String)dataSet.getValue("OBJECT_GUID");
               String name = (String)dataSet.getValue("SAM_ACCOUNT_NAME");
               if (manager != null && !manager.equals("-")) {
                  ArrayList attrList = new ArrayList<>(Arrays.asList("manager,sAMAccountName".split(",")));
                  Properties userProps = GroupSubscriptionHandler.getObjectDetails(objectGuid, domainName, attrList, true);
                  if ((ArrayList)userProps.get("manager") != null) {
                     String managerDN = (String)((ArrayList)userProps.get("manager")).get(0);
                     JSONObject managerProp = notifyMgrProps.optJSONObject(managerDN, new JSONObject());
                     ArrayList mngdGuidList = (ArrayList)managerProp.opt(managerDN);
                     if (mngdGuidList == null) {
                        mngdGuidList = new ArrayList();
                     }

                     if (!mngdGuidList.contains(objectGuid)) {
                        mngdGuidList.add(objectGuid);
                     }

                     Properties managerDetails = UserUtil.getUserObjectDetails(managerDN, domainName, attrList);
                     ArrayList managerName = (ArrayList)managerDetails.get("sAMAccountName");
                     managerProp.putOpt("OBJECT_GUID", mngdGuidList);
                     managerProp.putOpt("NAME", managerName);
                     managerProp.putOpt("MANAGER_ACTION_NAME", actionName);
                     notifyMgrProps.putOpt(managerDN, managerProp);
                  }
               }
            }
         } catch (Exception var31) {
            REPORT_LOGGER.log(Level.SEVERE, "Exception in getUserManagerProps", (Throwable)var31);
         } finally {
            DBUtil.closeQuietly(connection, dataSet);
         }
      } catch (Exception var33) {
         REPORT_LOGGER.log(Level.SEVERE, "Exception in getUserManagerProps", (Throwable)var33);
      }

      return notifyMgrProps;
   }

   public ArrayList getDCStatus() {
      return null;
   }

   @Override
   public void executeTask(ArrayList l, Hashtable dnDomainNameMap, JSONObject taskInput) {
   }

   public void updateUI() {
   }

   private void initTableDetails() {
      this.tableNames = ReportAttributeHandler.getInstance().getTableNames(this.reportId);
      int baseTableIndex = this.tableNames.indexOf(this.baseTableName);
      if (baseTableIndex > 0) {
         this.tableNames.remove(baseTableIndex);
         this.tableNames.add(0, this.baseTableName);
      }
   }

   public class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private JSONObject dnDomainNameMap = null;
      private Long loginId = null;

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, JSONObject dnDomainNameMap) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = dnDomainNameMap;
      }

      @Override
      public void run() {
         AbstractListener.this.errorMessage = null;
         AbstractListener.this.guidList = new ArrayList();
         Hashtable tableProps = AbstractListener.this.getQueueProps();

         for (int i = 0; i < this.containerList.size(); i++) {
            try {
               String dn = (String)this.containerList.get(i);
               AbstractListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
               tableProps.put("domainName", AbstractListener.this.domainName);
               AbstractListener.this.queue.setTableProps(tableProps);
               AbstractListener.REPORT_LOGGER.log(Level.INFO, "Getting the Empty Groups from the domain " + AbstractListener.this.domainName);
               AbstractListener.this.doAction(AbstractListener.this.domainName, this.loginId, dn, this.attributeList, this.listener);
               AbstractListener.this.updateQueue();
            } catch (NativeException var4) {
               AbstractListener.this.errorMessage = var4.getExceptionMsg();
            } catch (Exception var5) {
               AbstractListener.REPORT_LOGGER.log(Level.SEVERE, "Exception in run", (Throwable)var5);
               AbstractListener.this.errorMessage = var5.getMessage();
            }
         }

         AbstractListener.REPORT_LOGGER.log(Level.INFO, "Completed the Reports Count : " + AbstractListener.this.totalCount);
         AbstractListener.this.updatedCount = 0;
         AbstractListener.this.totalCount = 0;
         AbstractListener.this.completedAction();
      }
   }
}
