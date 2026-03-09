package com.adventnet.sym.adsm.common.webclient.reports;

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
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DBQueue;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.RestrictUsersHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mailalias.GSSelfServiceHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportTask;
import com.adventnet.sym.adsm.common.server.reports.UserAccountControl;
import com.adventnet.sym.adsm.common.server.reports.util.PasswordAgeUtil;
import com.adventnet.sym.adsm.common.server.usermanagement.UserMgmtUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.util.OUUtil;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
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
import org.apache.struts.validator.DynaValidatorForm;

public abstract class AbstractListener implements NativeListener, ReportTask {
   public static final int ADS_GROUP_TYPE_GLOBAL_GROUP = 2;
   public static final int ADS_GROUP_TYPE_DOMAIN_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_UNIVERSAL_GROUP = 8;
   public static final int ADS_GROUP_TYPE_SECURITY_ENABLED = Integer.MIN_VALUE;
   private static Logger reportLogger = Logger.getLogger("ReportLogger");
   String className = AbstractListener.class.getName();
   Logger outLog = Logger.getLogger(this.className);
   boolean data_available = true;
   protected Integer reportId = null;
   protected Long generationId = null;
   protected Long loginId = 1L;
   protected PrintWriter out = null;
   protected boolean isCompleted = true;
   protected boolean continueAction = true;
   protected boolean isGinaAction = false;
   protected long sleepMillis = 700L;
   private ArrayList updateList = null;
   protected DBQueue queue = null;
   protected String baseTableName = null;
   protected String resultTableName = null;
   protected String reportTableName = null;
   public String domainName = null;
   protected String onClickText = null;
   protected ArrayList guidList = null;
   protected String desc = "";
   protected String stepNoOfDays = "";
   protected boolean updateDetails = true;
   protected String noOfObjects = "unlimited";
   protected ArrayList toBeExecutedAttributeList = null;
   protected String title = "Active Directory Reports";
   protected Long categoryId = new Long(1003L);
   protected String tableKey = "OBJECT_GUID";
   protected String attrKey = "objectGUID";
   protected String attrKey2 = "objectGUID";
   protected String excludeDisabledUser = "false";
   protected String excludeSmartCardStatus = "false";
   protected int updatedCount = 0;
   protected int totalCount = 0;
   protected String errorMessage = null;
   protected int status = 0;
   private static char[] spec = new char[]{'\\', '\'', '&'};
   protected AdventNetResourceBundle rb = null;

   protected abstract void doAction(String var1, Long var2, String var3, ArrayList var4, NativeListener var5) throws Exception;

   public AbstractListener() {
      this.updateList = new ArrayList();
      this.guidList = new ArrayList();
      this.queue = DBQueue.getInstance();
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

   protected void updateOutList() {
      if (this.updateList.size() > 0) {
         reportLogger.log(Level.INFO, "REPORT UPDATE COUNTS : " + this.updateList.size());

         for (int i = 0; i < this.updateList.size() && i < 24; i++) {
            this.out.write((String)this.updateList.get(i));
            this.out.flush();
         }

         this.updateList.clear();
      }
   }

   public void updateUI(String str) {
      this.updatedCount++;
      if (this.out != null) {
         this.updateOutList();
         if (this.updatedCount <= 25) {
            this.out.write("<script>if(this.load) updateUI(" + str + ")</script>");
         }

         this.out.write("<script>updateCount(" + this.updatedCount + ")</script>");
         this.out.flush();
      } else {
         this.updateList.add("<script>updateUI(" + str + ")</script>");
      }
   }

   public void init(Row r) {
      this.rb = ResourceBundleMgr.getInstance().getBundle();
      this.baseTableName = (String)r.get("BASE_TABLE_NAME");
      this.resultTableName = (String)r.get("RESULT_TABLE_NAME");
      this.reportId = (Integer)r.get("REPORT_ID");
      this.onClickText = (String)r.get("ONCLICK_TEXT");
      this.title = this.rb.getString((String)r.get("REPORT_NAME"));
   }

   public void shutDownQueue() {
   }

   public void init(HttpServletRequest request, Row r) {
      reportLogger.log(Level.INFO, "REPORT QUEUE INITIALIZATION... ");
      HttpSession session = request.getSession();
      this.rb = ResourceBundleMgr.getInstance().getBundle(request);
      this.baseTableName = (String)r.get("BASE_TABLE_NAME");
      this.resultTableName = (String)r.get("RESULT_TABLE_NAME");
      this.reportId = (Integer)r.get("REPORT_ID");
      this.onClickText = (String)r.get("ONCLICK_TEXT");
      this.title = this.rb.getString((String)r.get("REPORT_NAME"));
      this.setGenerationId(request);
   }

   public Hashtable getQueueProps() {
      Hashtable tableProps = new Hashtable();
      tableProps.put("baseTableName", this.baseTableName);
      tableProps.put("resultTableName", this.resultTableName);
      tableProps.put("generationId", this.generationId);
      tableProps.put("resultHandling", "addOrUpdate");
      return tableProps;
   }

   public void setGenerationId(HttpServletRequest request) {
      HttpSession session = request.getSession();
      this.loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      String generationIdStr = request.getParameter("generationId");
      reportLogger.log(Level.INFO, "Generation Id Str : " + generationIdStr);
      if (generationIdStr != null && !generationIdStr.equalsIgnoreCase("null")) {
         try {
            this.generationId = Long.parseLong(generationIdStr);
         } catch (Exception var5) {
            var5.printStackTrace();
            this.generationId = null;
         }
      } else {
         String domains = request.getParameter("domains");
         if (domains == null) {
            domains = DomainHandler.getDefaultDomain(this.loginId);
         }

         if (domains != null) {
            this.generationId = ReportHandler.getRecentlyGeneratedReports(domains, this.reportId, this.loginId);
         } else {
            this.generationId = ReportHandler.getRecentlyGeneratedReports(this.reportId, this.loginId);
         }

         reportLogger.log(Level.INFO, "Recently Generated Id : " + this.generationId);
      }
   }

   public void setGenerationId(Long id) {
      this.generationId = id;
   }

   public void setDisabledUserStatus(String val) {
      this.excludeDisabledUser = val;
   }

   public void setSmartCardUserStatus(String val) {
      this.excludeSmartCardStatus = val;
   }

   public void setInputParams(HttpServletRequest request, ReportBean bean) {
   }

   public void setWriter(PrintWriter o) {
      this.out = o;
   }

   public Long getGenerationId() {
      return this.generationId;
   }

   public ArrayList getGuidList() {
      return this.guidList;
   }

   public String getResultTableName() {
      return this.resultTableName;
   }

   public ArrayList getContainerList(HttpServletRequest request, ReportBean bean) {
      ArrayList list = new ArrayList();
      String[] domains = (String[])bean.get("domains");
      Hashtable domainOUList = (Hashtable)bean.get("domainOUList");
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      ArrayList ous = (ArrayList)aaaDetails.get("OUs");

      for (int i = 0; domains != null && i < domains.length; i++) {
         ArrayList ouList = (ArrayList)domainOUList.get(domains[i]);
         if (ouList != null && ouList.size() != 0) {
            list.addAll(OUUtil.getParentOUs(ouList));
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
               long timeInMillis = CommonUtil.getTimeForPwdProp(longObj);
               long maxPwdAgeInMillis = CustomPolicyUtil.getMaxPwdAge((ArrayList)prop.get("msDS-ResultantPSO"), this.domainName);
               ArrayList controlValues = (ArrayList)prop.get("userAccountControl");
               Integer obj = new Integer((String)controlValues.get(0));
               int val = obj;
               if ((val & 65536) == 65536) {
                  str = "adssp.reports.adreport.status.never_expires";
               } else if (maxPwdAgeInMillis != 0L) {
                  Long pwdExpDateInMillis = timeInMillis + maxPwdAgeInMillis;
                  str = PasswordAgeUtil.getNoOfDaysToExpire(pwdExpDateInMillis);
                  if (!"adssp.reports.adreport.status.expires_today".equals(str) && !"adssp.reports.adreport.status.expired".equals(str)) {
                     str = "adssp.reports.adreport.status.active";
                  }
               }
            }

            ret.add(str);
         } else if (columnName.equalsIgnoreCase("ACCOUNT_STATUS") || columnName.equalsIgnoreCase("COMPUTER_STATUS")) {
            Integer obj = new Integer((String)values.get(0));
            int val = obj;
            ret.add(UserAccountControl.getAccountStatus(val));
         } else if (columnName.equalsIgnoreCase("SMARTCARD_USER")) {
            Integer obj = new Integer((String)values.get(0));
            int val = obj;
            ret.add(UserAccountControl.getSmartcardStatus(val));
         } else if (columnName.equalsIgnoreCase("TRUSTED_FOR_DELEGATION")) {
            Integer obj = new Integer((String)values.get(0));
            int val = obj;
            ret.add(UserAccountControl.delegationTrust(val));
         } else if (columnName.equalsIgnoreCase("Role")) {
            Integer obj = new Integer((String)values.get(0));
            int val = obj;
            if ((val & 4096) == 4096) {
               ret.add("adssp.reports.adreport.status.workstation_server");
            } else {
               ret.add("adssp.reports.adreport.status.domaincontroller");
            }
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
            String ouName = ReportAttributeHandler.getInstance().getOUName(this.domainName, (String)values.get(0));
            if (ouName != null && !ouName.equals("")) {
               ret.add(ouName);
            } else {
               ret.add("-");
            }
         } else if (ldapName.equalsIgnoreCase("msExchHideFromAddressLists")
            || ldapName.equalsIgnoreCase("deliverAndReDirect")
            || ldapName.equalsIgnoreCase("msExchRequireAuthToSendTo")
            || ldapName.equalsIgnoreCase("printDuplexSupported")
            || ldapName.equalsIgnoreCase("printKeepPrintedJobs")
            || ldapName.equalsIgnoreCase("printColor")
            || ldapName.equalsIgnoreCase("printCollate")
            || ldapName.equalsIgnoreCase("printStaplingSupported")
            || ldapName.equalsIgnoreCase("msNPAllowDialin")
            || ldapName.equalsIgnoreCase("mDBuseDefaults")) {
            if (values.get(0).equals("1")) {
               ret.add("adssp.page.button.yes.message");
            } else {
               ret.add("adssp.page.button.no.message");
            }
         } else if (ldapName.equalsIgnoreCase("deletedItemFlags")) {
            if (values.get(0).equals("3")) {
               ret.add("adssp.page.button.no.message");
            } else {
               ret.add("adssp.page.button.yes.message");
            }
         } else if (ldapName.equalsIgnoreCase("garbageCollPeriod")) {
            long l = Long.parseLong((String)values.get(0));
            l /= 86400L;
            ret.add(String.valueOf(l));
         } else if (columnName.equalsIgnoreCase("OMA")) {
            if (!values.get(0).equals("0") && !values.get(0).equals("1") && !values.get(0).equals("4") && !values.get(0).equals("5")) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("HTTP_PROTOCOL")) {
            if (values.contains(UserMgmtUtil.HTTP_DISABLE)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("IMAP4_PROTOCOL")) {
            if (values.contains(UserMgmtUtil.IMAP4_DISABLE)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("POP3_PROTOCOL")) {
            if (values.contains(UserMgmtUtil.POP3_DISABLE)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("WHEN_CREATED")
            || columnName.equalsIgnoreCase("WHEN_CHANGED")
            || columnName.equalsIgnoreCase("LAST_LOGON_TIME")
            || columnName.equalsIgnoreCase("LAST_LOGON_TIMESTAMP")
            || columnName.equalsIgnoreCase("LAST_LOGOFF_TIME")
            || columnName.equalsIgnoreCase("BAD_PASSWORD_TIME")
            || columnName.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")
            || columnName.equalsIgnoreCase("ACCOUNT_LOCK_ON_TIME")
            || columnName.equalsIgnoreCase("PASSWORD_LAST_SET")
            || columnName.equalsIgnoreCase("CHANGED_ON")
            || columnName.equalsIgnoreCase("CREATED_ON")
            || columnName.equalsIgnoreCase("MESSAGE_SIZE")
            || columnName.equalsIgnoreCase("CREATION_TIME")
            || columnName.equalsIgnoreCase("LAST_ACCESS_TIME")
            || columnName.equalsIgnoreCase("LAST_WRITE_TIME")
            || columnName.equalsIgnoreCase("MODIFIED_TIME")
            || columnName.equalsIgnoreCase("LOCK_OUT_TIME")
            || ldapName.equalsIgnoreCase("accountExpires")) {
            long l = System.currentTimeMillis();

            try {
               l = Long.parseLong((String)values.get(0));
               if (ldapName.equalsIgnoreCase("accountExpires") && l >= 5223372036854775807L) {
                  l = 0L;
               }
            } catch (Exception var18) {
               var18.printStackTrace();
               l = System.currentTimeMillis();
            }

            ret.add(new Long(l));
         } else if (columnName.equalsIgnoreCase("SIZE")) {
            long l = Long.parseLong((String)values.get(0));
            ret.add(new Long(l));
         } else if (columnName.equalsIgnoreCase("PASSWORD_EXPIRY_DATE")) {
            Long longObj = new Long((String)values.get(0));
            long timeInMillis = 0L;
            if (longObj != 0L) {
               timeInMillis = CommonUtil.getTimeForPwdProp(longObj);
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
               long timeInMillis = CommonUtil.getTimeForPwdProp(longObj);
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
               long l = CommonUtil.getNoOfDays(longObj);
               str = String.valueOf(l);
               if (l == 0L) {
                  str = "adssp.reports.adreport.status.today";
               }
            }

            ret.add(str);
         } else if (columnName.equalsIgnoreCase("LOCK_OUT_DURATION") || columnName.equalsIgnoreCase("LOCK_OUT_OBS_WINDOW")) {
            long l = Long.parseLong((String)values.get(0));
            l /= 600000000L;
            ret.add(String.valueOf(l));
         } else if (columnName.equalsIgnoreCase("PWD_PROPS")) {
            Integer integer = Integer.parseInt((String)values.get(0));
            if (integer.equals(0)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("COMP_CONFIG")) {
            Integer integer = Integer.parseInt((String)values.get(0));
            if (integer.equals(0)) {
               ret.add("adssp.reports.adreport.status.enabled");
            } else if (integer.equals(1)) {
               ret.add("adssp.reports.adreport.status.enabled");
            } else if (integer.equals(2)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else if (integer.equals(3)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("USER_CONFIG")) {
            Integer integer = Integer.parseInt((String)values.get(0));
            if (integer.equals(0)) {
               ret.add("adssp.reports.adreport.status.enabled");
            } else if (integer.equals(1)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else if (integer.equals(2)) {
               ret.add("adssp.reports.adreport.status.enabled");
            } else if (integer.equals(3)) {
               ret.add("adssp.reports.adreport.status.disabled");
            } else {
               ret.add("adssp.reports.adreport.status.enabled");
            }
         } else if (columnName.equalsIgnoreCase("USER_VERSION")) {
            Integer integer = Integer.parseInt((String)values.get(0));
            int ver = integer;
            ret.add(new Integer(ver / 65536));
         } else if (columnName.equalsIgnoreCase("COMPUTER_VERSION")) {
            Integer integer = Integer.parseInt((String)values.get(0));
            int ver = integer;
            ret.add(new Integer(ver % 65536));
         } else if (ldapName.equalsIgnoreCase("member")) {
            for (int j = 0; j < values.size(); j++) {
               Properties p = (Properties)values.get(j);
               String cn = p.getProperty("cn");
               if (columnName.equalsIgnoreCase("MEMBERS")) {
                  String dn = p.getProperty("distinguishedName");
                  String ouName = StrUtil.getCanonicalName(dn, 1);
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
         } else if (ldapName.equalsIgnoreCase("msRADIUSFramedIPAddress")) {
            Integer objValue = Integer.parseInt((String)values.get(0));
            int intVal = objValue;
            int[] res = new int[4];

            for (int i = 0; i < 4; i++) {
               int sumOfSub = 0;
               int nextRes = intVal;

               for (int jx = 0; jx < i; jx++) {
                  sumOfSub = res[jx];
                  nextRes = (nextRes - sumOfSub) / 256;
               }

               res[i] = nextRes % 256;
            }

            String result = "";

            for (int i = res.length - 1; i >= 0; i--) {
               int jx = res[i];
               result = result + String.valueOf(jx);
               if (i > 0) {
                  result = result + ".";
               }
            }

            ret.add(result);
         } else {
            ret = values;
         }
      } else {
         if (columnName.equalsIgnoreCase("WHEN_CREATED")
            || columnName.equalsIgnoreCase("WHEN_CHANGED")
            || columnName.equalsIgnoreCase("LAST_LOGON_TIME")
            || columnName.equalsIgnoreCase("LAST_LOGON_TIMESTAMP")
            || columnName.equalsIgnoreCase("LAST_LOGOFF_TIME")
            || columnName.equalsIgnoreCase("BAD_PASSWORD_TIME")
            || columnName.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")
            || columnName.equalsIgnoreCase("ACCOUNT_LOCK_ON_TIME")
            || columnName.equalsIgnoreCase("CHANGED_ON")
            || columnName.equalsIgnoreCase("CREATED_ON")
            || columnName.equalsIgnoreCase("MESSAGE_SIZE")
            || columnName.equalsIgnoreCase("CREATION_TIME")
            || columnName.equalsIgnoreCase("MODIFIED_TIME")
            || columnName.equalsIgnoreCase("LOCK_OUT_TIME")) {
            ret.add(new Long(0L));
            return ret;
         }

         if (columnName.equalsIgnoreCase("HIDDEN_TO_ADDRESSLISTS")
            || columnName.equalsIgnoreCase("DELIVER_AND_REDIRECT")
            || columnName.equalsIgnoreCase("REQUIRE_AUTH")
            || columnName.equalsIgnoreCase("PERMANENT_DELETION")
            || columnName.equalsIgnoreCase("ALLOW_DIALIN")) {
            ret.add("adssp.page.button.no.message");
         } else if (!columnName.equalsIgnoreCase("HTTP_PROTOCOL")
            && !columnName.equalsIgnoreCase("IMAP4_PROTOCOL")
            && !columnName.equalsIgnoreCase("POP3_PROTOCOL")
            && !columnName.equalsIgnoreCase("OMA")) {
            if (!columnName.equalsIgnoreCase("DOMAIN_NAME")) {
               return null;
            }

            ret.add(this.domainName);
         } else {
            ret.add("adssp.reports.adreport.status.enabled");
         }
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
      String ret = null;
      return obj.toString();
   }

   public void addRow(Properties prop, String guid, Hashtable tableRowMap, Hashtable relationalTableRowMap, Hashtable uiValues) {
      new ArrayList();
      ArrayList tableNames = ReportAttributeHandler.getInstance().getTableNames(this.reportId);
      Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
      int baseTableIndex = tableNames.indexOf(this.baseTableName);
      if (baseTableIndex > 0) {
         tableNames.remove(baseTableIndex);
         tableNames.add(0, this.baseTableName);
      }

      ArrayList viewAttributeList = ReportAttributeHandler.getInstance().getViewAttributes(this.reportId);

      for (int i = 0; i < tableNames.size(); i++) {
         String tableName = (String)tableNames.get(i);
         ArrayList attributeList = ReportAttributeHandler.getInstance().getAttributes(tableName, this.reportId);
         ArrayList rowList = new ArrayList();
         Row r = null;
         Integer relationalType = null;
         ArrayList multipleTableRowList = new ArrayList();

         for (int j = 0; j < attributeList.size(); j++) {
            Properties p = (Properties)attributeList.get(j);
            String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
            String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
            Integer attributeId = (Integer)p.get("ATTRIB_ID");
            relationalType = (Integer)p.get("RELATIONAL_TYPE");
            if (this.toBeExecutedAttributeList == null || this.toBeExecutedAttributeList.contains(ldapName)) {
               ArrayList values = (ArrayList)prop.get(ldapName);
               values = this.getDBCustomizedValues(columnName, ldapName, prop);
               StringBuffer buf = new StringBuffer();
               if (relationalType.equals(new Integer(1))) {
                  buf.append("-");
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
                        buf.append(value);
                        if (k != values.size() - 1) {
                           buf.append(",");
                        }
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
                  buf.append(values.get(0));
               } else {
                  if (r == null) {
                     r = new Row(tableName);
                  }

                  if (!tableName.equalsIgnoreCase("adsmusercustomdetails")) {
                     r.set(columnName, "-");
                  }

                  buf.append("-");
               }

               if (viewAttributeList.contains(attributeId)) {
                  uiValues.put(attributeId, buf.toString());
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
         reportLogger.log(Level.INFO, prop.toString());
         return null;
      } else {
         return (String)guids.get(0);
      }
   }

   public void addRow(Properties prop) {
      if (this.noOfObjects == null) {
         this.continueAction = false;
         reportLogger.log(Level.INFO, "Number Of Objects exceeded beyond the License Limit");
      } else {
         if (!this.noOfObjects.equalsIgnoreCase("unlimited")) {
            int licensedCount = 100;

            try {
               licensedCount = Integer.parseInt(this.noOfObjects);
               if (this.totalCount >= licensedCount) {
                  this.updateQueue();
                  this.continueAction = false;
                  reportLogger.log(Level.INFO, "Number Of Objects exceeded beyond the License Limit");
                  return;
               }
            } catch (Exception var16) {
               var16.printStackTrace();
            }
         }

         try {
            DataObject RUObj = RestrictUsersHandler.getListOfColumns("StaleAccountUsers");
            String guid = this.getGuid(prop);
            Criteria RUCrit = new Criteria(new Column("StaleAccountUsers", "OBJECT_GUID"), guid, 0);
            Row RURow = RUObj.getRow("StaleAccountUsers", RUCrit);
            if (RURow == null) {
               if (guid == null) {
                  reportLogger.log(Level.INFO, "SID is NULL for the Properties : " + prop);
                  return;
               }

               this.totalCount++;
               Hashtable tableRowMap = new Hashtable();
               Hashtable relationalTableRowMap = new Hashtable();
               Hashtable uiValues = new Hashtable();
               String accStatus = "";
               String smartCardStatus = "";
               if (prop.get("userAccountControl") != null) {
                  ArrayList list = (ArrayList)prop.get("userAccountControl");
                  Integer uacVal = Integer.parseInt((String)list.get(0));
                  accStatus = UserAccountControl.getAccountStatus(uacVal);
                  smartCardStatus = UserAccountControl.getSmartcardStatus(uacVal);
               }

               this.addRow(prop, guid, tableRowMap, relationalTableRowMap, uiValues);
               this.queue.add(this.generationId, guid, tableRowMap, relationalTableRowMap);
               if (!this.guidList.contains(guid)) {
                  this.guidList.add(guid);
               }

               StringBuffer b = new StringBuffer();
               b.append("[");
               ArrayList viewAttributeList = ReportAttributeHandler.getInstance().getViewAttributes(this.reportId);

               for (int i = 0; i < viewAttributeList.size(); i++) {
                  Integer attributeId = (Integer)viewAttributeList.get(i);
                  b.append("'");
                  String s = (String)uiValues.get(attributeId);
                  if (s != null && !s.trim().equalsIgnoreCase("")) {
                     s = this.getDynamicUpdateValues(attributeId, s);
                     b.append(this.rb.getString(s));
                  } else {
                     b.append("-");
                  }

                  b.append("'");
                  if (i != viewAttributeList.size() - 1) {
                     b.append(",");
                  }
               }

               b.append("]");
               if (("false".equals(this.excludeDisabledUser) || accStatus.indexOf("enabled") != -1)
                  && ("false".equals(this.excludeSmartCardStatus) || smartCardStatus.indexOf("disabled") != -1)) {
                  this.updateUI(b.toString());
               }

               this.queue.checkForNextUpdate(this.generationId);
            }
         } catch (Exception var17) {
            var17.printStackTrace();
         }
      }
   }

   protected String getDescription(String msg, Object day, String[] domainList, Hashtable dnDomainNameMap) {
      String domains = "";
      if (domainList == null) {
         return "";
      } else {
         for (int i = 0; i < domainList.length; i++) {
            if (i != 0) {
               domains = domains + ", ";
            }

            String val = domainList[i];
            if (!val.equalsIgnoreCase("")) {
               domains = domains + dnDomainNameMap.get(val);
            }
         }

         return day != null ? MessageFormat.format(this.rb.getString(msg), day, domains) : MessageFormat.format(this.rb.getString(msg), domains);
      }
   }

   public void start(Integer reportId, HttpServletRequest request, ReportBean bean) {
      try {
         HttpSession session = request.getSession();
         this.loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (!this.isCompleted) {
            return;
         }

         this.isCompleted = false;
         this.continueAction = true;
         String[] domainList = request.getParameterValues("domains");
         Hashtable dnDomainNameMap = (Hashtable)bean.get("dnDomainNameMap");
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", request.getParameter("domainName"));
         reportProps.put("DESCRIPTION", this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         ArrayList attributeList = this.getAttributeList();
         this.desc = "";
         this.status = 1;
         this.start(attributeList, request, bean);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public ArrayList getAttributeList() {
      ArrayList attributeList = new ArrayList();
      ArrayList tableNames = ReportAttributeHandler.getInstance().getTableNames(this.reportId);

      for (int i = 0; i < tableNames.size(); i++) {
         ArrayList l = ReportAttributeHandler.getInstance().getAttributes((String)tableNames.get(i), this.reportId);

         for (int j = 0; j < l.size(); j++) {
            Properties p = (Properties)l.get(j);
            attributeList.add(p.get("ATTRIB_LDAP_NAME"));
         }
      }

      attributeList.add("objectSID");
      if (!attributeList.contains("objectGUID")) {
         attributeList.add("objectGUID");
      }

      return attributeList;
   }

   protected void updateQueue() {
      if (this.updateDetails) {
         while (!this.queue.isCompleted(this.generationId)) {
            try {
               Thread.sleep(100L);
            } catch (Exception var2) {
               var2.printStackTrace();
            }
         }
      }
   }

   protected void completedAction() {
      if (this.updateDetails) {
         reportLogger.log(Level.INFO, "Receiving Completed Action");
         this.updateQueue();
         reportLogger.log(Level.INFO, "Updating Completed Action");
         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.desc, this.loginId);
         Hashtable params = new Hashtable();
         params.put("STEPDays", this.stepNoOfDays);
         ReportHandler.updateReportParams(params, this.generationId);
      }

      this.isCompleted = true;
   }

   public void stop(HttpServletRequest request) {
      reportLogger.log(Level.INFO, "Receiving Stop Action");
      this.continueAction = false;

      while (!this.isCompleted) {
         try {
            Thread.sleep(100L);
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }
   }

   public boolean isCompleted() {
      return !this.continueAction;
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
            } catch (Exception var6) {
               var6.printStackTrace();
               this.out.write("<b> Error Occured : " + var6.getMessage() + " </b>");
            }
         }

         reportLogger.log(Level.INFO, "continueAction :" + this.continueAction + " isCompleted : " + this.isCompleted);
         boolean check = true;

         try {
            if (this.out == null || this.out.checkError() || !this.isCompleted) {
               check = false;
            }
         } catch (Exception var7) {
            check = false;
            var7.printStackTrace();
         }

         if (check) {
            try {
               this.setClientButtons(false);
               this.updateOutList();
               if (this.out != null) {
                  this.out.flush();
               }
            } catch (Exception var5) {
               var5.printStackTrace();
            }
         }

         this.out = null;
      }
   }

   public void setReportRows(HttpServletRequest request, DynaValidatorForm bean, ArrayList attributelist, String action) {
      ArrayList tableNames = new ArrayList();
      Criteria crit = this.getColumnSearchCriteria(request, bean, attributelist, tableNames);
      String statusExDisUser = (String)bean.get("EXCLUDE_DISABLED_USER");
      if (statusExDisUser.equalsIgnoreCase("true")) {
         if (!tableNames.contains("ADSMUserGeneralDetails")) {
            tableNames.add("ADSMUserGeneralDetails");
         }

         Criteria excludeDisabledUser = new Criteria(new Column("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1);
         if (crit != null) {
            crit = crit.and(excludeDisabledUser);
         } else {
            crit = excludeDisabledUser;
         }
      }

      String statusExSmartcardUser = "false";

      try {
         statusExSmartcardUser = (String)bean.get("EXCLUDE_SMARTCARD_USER");
      } catch (IllegalArgumentException var18) {
         reportLogger.log(Level.INFO, "IllegalArgumentException :: EXCLUDE_SMARTCARD_USER property does not exists");
      }

      if (statusExSmartcardUser.equalsIgnoreCase("true")) {
         if (!tableNames.contains("ADSMUserGeneralDetails")) {
            tableNames.add("ADSMUserGeneralDetails");
         }

         Criteria excludeSmartcardUser = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1);
         if (crit != null) {
            crit = crit.and(excludeSmartcardUser);
         } else {
            crit = excludeSmartcardUser;
         }
      }

      SelectQuery sq = this.getCountSQ(crit, tableNames);
      Integer count = ReportHandler.getCount(sq);
      reportLogger.log(Level.INFO, "REPORT COUNT : " + count);
      if (count != null && count != 0) {
         Integer range = (Integer)bean.get("RANGE");
         Long startIndex = (Long)bean.get("FROM_INDEX");
         Integer attributeId = (Integer)bean.get("attributeId");
         if (attributeId == null || attributeId.equals(new Integer(-1))) {
            attributeId = this.getDefaultSortingProp(attributelist);
         }

         String ascending = (String)bean.get("ascending");
         if (action.equalsIgnoreCase("showList") || action.equalsIgnoreCase("RestrictShowList")) {
            Properties attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
            if (attributeProp == null) {
               attributeId = this.getDefaultSortingProp(attributelist);
               attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
            }

            Hashtable multipleValuesSids = new Hashtable();
            ArrayList list = this.getRows(
               attributelist, attributeProp, Boolean.valueOf(ascending), startIndex.intValue(), range, multipleValuesSids, crit, new Hashtable()
            );
            ReportHandler.getMultipleValues(attributelist, multipleValuesSids, this.tableKey);
            this.getCustomizedMultipleValues(multipleValuesSids);
            request.setAttribute("multipleValuesSids", multipleValuesSids);
            request.setAttribute("result", list);
         }

         bean.set("attributeId", attributeId);
         if (ascending.equals("true")) {
            request.setAttribute("sortImage", "images/sortdown.gif");
         } else {
            request.setAttribute("sortImage", "images/sortup.gif");
         }

         request.setAttribute("recordsCount", count);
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
         var9.printStackTrace();
      }

      return sq;
   }

   public Criteria getColumnSearchCriteria(HttpServletRequest request, DynaValidatorForm bean, ArrayList attributeList, ArrayList tableNames) {
      Criteria crit = null;

      try {
         String searchString = (String)bean.get("searchString");
         boolean search = false;
         if (request.getParameter("search") != null) {
            searchString = "";
            search = true;
         }

         for (int i = 0; i < attributeList.size(); i++) {
            Properties p = (Properties)attributeList.get(i);
            Integer id = (Integer)p.get("ATTRIB_ID");
            String val = null;
            if (search) {
               if (request.getParameter("search" + id.toString()) != null) {
                  val = request.getParameter("search" + id);
                  if (!searchString.equalsIgnoreCase("")) {
                     searchString = searchString + "&";
                  }

                  searchString = searchString + "search" + id + "=" + val;
               }
            } else {
               val = this.getSearchString(searchString, id);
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
               String columnName = p.getProperty("ATTRIB_COLUMN_NAME");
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

         if (search) {
            bean.set("searchString", searchString);
            bean.set("FROM_INDEX", 1L);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return crit;
   }

   public String getSearchString(String searchString, Integer id) {
      String val = "";
      int index = searchString.indexOf("search" + id + "=");
      if (index != -1) {
         if (searchString.indexOf("&", index) != -1) {
            val = searchString.substring(searchString.indexOf("=", index) + 1, searchString.indexOf("&search", index));
         } else {
            val = searchString.substring(searchString.indexOf("=", index) + 1);
         }
      }

      return val;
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

      for (int i = 0; i < list.size(); i++) {
         Properties p = (Properties)list.get(i);
         String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
         String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
         if (this.reportId == 2 || this.reportId == 3) {
            id = this.getDefaultSortingProp(list, "PASSWORD_EXPIRY_DATE");
            break;
         }

         if (!ldapName.equalsIgnoreCase("memberOf") && !ldapName.equalsIgnoreCase("member") && !ldapName.equalsIgnoreCase("logonHours")) {
            id = (Integer)p.get("ATTRIB_ID");
            break;
         }
      }

      return id;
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

   public Boolean exportSSPReports(Hashtable props) {
      return ReportExportUtil.exportSSPReports(props);
   }

   public Boolean exportReport(int reportId, Long generationId, Long scheduleId, Long loginId, ReportTask listener, Hashtable props, Hashtable deliveryStatus) {
      this.setGenerationId(generationId);
      return ReportExportUtil.exportReport(reportId, generationId, scheduleId, loginId, listener, props, deliveryStatus);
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
         ReportBean bean = (ReportBean)session.getAttribute("ReportBean");
         String reportIdStr = request.getParameter("reportId");
         Integer reportId = Integer.parseInt(reportIdStr);
         if (reportId > 300 && reportId < 309 && reportId != 306) {
            bean = (ReportBean)session.getAttribute("RestrictedBean");
         }

         Integer attributeId = (Integer)bean.get("attributeId");
         String ascending = (String)bean.get("ascending");
         Properties attributeProp = ReportHandler.getAttributeProp(attributeId, attributelist);
         Hashtable multipleValuesSids = new Hashtable();
         ArrayList tableNames = new ArrayList();
         Criteria crit = null;
         new ArrayList();
         crit = this.getColumnSearchCriteria(request, bean, attributelist, tableNames);
         String statusExDisUser = (String)bean.get("EXCLUDE_DISABLED_USER");
         if (statusExDisUser.equalsIgnoreCase("true")) {
            Criteria excludeDisabledUser = new Criteria(new Column("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1);
            if (crit != null) {
               crit = crit.and(excludeDisabledUser);
            } else {
               crit = excludeDisabledUser;
            }
         }

         String statusExSmartcardUser = "false";

         try {
            statusExSmartcardUser = (String)bean.get("EXCLUDE_SMARTCARD_USER");
         } catch (IllegalArgumentException var29) {
            reportLogger.log(Level.INFO, "IllegalArgumentException :: EXCLUDE_SMARTCARD_USER property does not exists");
         }

         if (statusExSmartcardUser.equalsIgnoreCase("true")) {
            Criteria excludeSmartcardUser = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1);
            if (crit != null) {
               crit = crit.and(excludeSmartcardUser);
            } else {
               crit = excludeSmartcardUser;
            }
         }

         ArrayList list = this.getRows(attributelist, attributeProp, Boolean.valueOf(ascending), -1, -1, multipleValuesSids, crit, new Hashtable());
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
         JRDesignUtil.fillBand(columnWidths, jasperDesign, headerBand, detailBand, attributelist, reportType, request);
         JasperReport jasperReport = JasperCompileManager.compileReport(jasperDesign);
         JasperPrint print = null;

         try {
            inputParams.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
            inputParams.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
            Locale locale = ResourceBundleMgr.getInstance().getBundle(request).getLocale();
            String userLang = locale.getLanguage();
            inputParams.put("reportLan", userLang);
            if (reportList.equals("true")) {
               inputParams.put("title", this.title);
            } else {
               inputParams.put("title", " ");
            }

            print = JasperFillManager.fillReport(jasperReport, inputParams, dataSource);
         } catch (Exception var28) {
            var28.printStackTrace();
            reportLogger.log(Level.INFO, "Input Params After Filling " + inputParams);
            return;
         }

         if (request.getAttribute("STORAGE_PATH") != null) {
            String dir = (String)request.getAttribute("STORAGE_PATH");
            ReportExportUtil.exportAs(reportType, print, reportFileName, null, dir);
         } else if (reportType.toLowerCase().indexOf("pdf") != -1) {
            response.reset();
            com.manageengine.adssp.server.reports.export.ReportExporter.getInstance().exportAsPdf(print, reportFileName, response, request);
         } else if (reportType.toLowerCase().indexOf("jpg") != -1) {
            com.manageengine.adssp.server.reports.export.ReportExporter.getInstance().exportAsJpeg(print, reportFileName, response);
         } else if (reportType.toLowerCase().indexOf("html") != -1) {
            reportLogger.log(Level.INFO, "The reportFileName in abs exportreport is : " + reportFileName);
            com.manageengine.adssp.server.reports.export.ReportExporter.getInstance()
               .exportAsHtml(print, reportFileName, response, request.getSession(), false);
         } else if (reportType.toLowerCase().indexOf("xls") != -1) {
            com.manageengine.adssp.server.reports.export.ReportExporter.getInstance().exportAsXls(print, reportFileName, response);
         } else if (reportType.toLowerCase().indexOf("csv") != -1) {
            com.manageengine.adssp.server.reports.export.ReportExporter.getInstance().exportAsCsv(print, reportFileName, response);
         } else {
            reportLogger.log(Level.INFO, "Invalid Report Type");
         }
      } catch (Exception var30) {
         var30.printStackTrace();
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
      Hashtable schedulerProps
   ) {
      return this.getRows(
         this.generationId, this.resultTableName, attributeList, attributeProp, ascending, startIndex, numOfObjects, multipleValuesSids, crit, schedulerProps
      );
   }

   public Properties getUserManagerProps(Integer reportId, Long generationId, String domainName, Hashtable props) {
      Properties notifyMgrProps = new Properties();

      try {
         Connection connection = null;
         DataSet dataSet = null;
         Properties mailServerProp = null;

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
            if (props != null && "true".equals(props.get("NOTIFY_ENROLLED"))) {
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
            if (props != null && "true".equals(props.get("EXCLUDE_DISABLED_USERS"))) {
               cri = cri.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1));
            }

            if (props != null && "true".equals(props.get("EXCLUDE_SMARTCARD_USERS"))) {
               cri = cri.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1));
            }

            query.setCriteria(cri);
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(query, connection);
            AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

            while (dataSet.next()) {
               String displayName = (String)dataSet.getValue("DISPLAY_NAME");
               String manager = (String)dataSet.getValue("MANAGER");
               String objectGuid = (String)dataSet.getValue("OBJECT_GUID");
               String name = (String)dataSet.getValue("SAM_ACCOUNT_NAME");
               if (manager != null && !manager.equals("-")) {
                  ArrayList attrList = new ArrayList<>(Arrays.asList("manager"));
                  Properties userProps = GSSelfServiceHandler.getObjectDetails(objectGuid, domainName, attrList, true);
                  if ((ArrayList)userProps.get("manager") != null) {
                     String managerDN = (String)((ArrayList)userProps.get("manager")).get(0);
                     ArrayList mngdGuidList = (ArrayList)notifyMgrProps.get(managerDN);
                     if (mngdGuidList == null) {
                        mngdGuidList = new ArrayList();
                     }

                     if (!mngdGuidList.contains(objectGuid)) {
                        mngdGuidList.add(objectGuid);
                     }

                     notifyMgrProps.put(managerDN, mngdGuidList);
                  }
               }
            }
         } catch (Exception var38) {
            var38.printStackTrace();
         } finally {
            if (dataSet != null) {
               try {
                  dataSet.close();
               } catch (SQLException var37) {
                  var37.printStackTrace();
               }
            }

            if (connection != null) {
               try {
                  connection.close();
               } catch (SQLException var36) {
                  var36.printStackTrace();
               }
            }
         }
      } catch (Exception var40) {
         var40.printStackTrace();
      }

      return notifyMgrProps;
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
      Hashtable schedulerProps
   ) {
      Connection connection = null;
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

         if (schedulerProps != null && "true".equals(schedulerProps.get("NOTIFY_ENROLLED"))) {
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

         if (schedulerProps != null && "true".equals(schedulerProps.get("EXCLUDE_DISABLED_USERS"))) {
            Criteria criteria = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1);
            if (crit != null) {
               crit = crit.and(criteria);
            } else {
               crit = criteria;
            }
         }

         if (schedulerProps != null && "true".equals(schedulerProps.get("EXCLUDE_SMARTCARD_USERS"))) {
            Criteria criteria = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1);
            if (crit != null) {
               crit = crit.and(criteria);
            } else {
               crit = criteria;
            }
         }

         query.addSelectColumns(selectColumnList);
         query.addSelectColumn(new Column(tableName, this.tableKey));
         Criteria generationCriteria = new Criteria(new Column(tableName, "REPORT_GENERATION_ID"), generationId, 0);
         if (crit != null) {
            generationCriteria = generationCriteria.and(crit);
         }

         query.setCriteria(generationCriteria);
         if (startIndex != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         if (attributeProp != null) {
            SortColumn sortcolumn = new SortColumn(
               new Column(attributeProp.getProperty("TABLE_NAME"), attributeProp.getProperty("ATTRIB_COLUMN_NAME")), ascending
            );
            query.addSortColumn(sortcolumn);
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         reportLogger.log(Level.INFO, "The Query String : " + relationalAPI.getSelectSQL(query));
         connection = relationalAPI.getConnection();
         DataSet dataSet = relationalAPI.executeQuery(query, connection);
         resultList = new ArrayList();

         while (dataSet.next()) {
            Hashtable resultTable = new Hashtable();
            this.fillResult(dataSet, resultTable, attributeList);
            this.fillResult(dataSet, resultTable, onClickTextAttributeList);
            String guid = (String)dataSet.getValue(selectColumnList.size() + 1);
            if (guid != null) {
               resultTable.put(this.tableKey, guid);
            }

            if (relationalTypePresent) {
               multipleValuesSids.put(guid, new Hashtable());
            }

            this.fillOnClickText(resultTable);
            resultList.add(resultTable);
         }

         dataSet.close();
      } catch (Exception var32) {
         var32.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var31) {
            var31.printStackTrace();
         }
      }

      return resultList;
   }

   private void fillResult(DataSet dataSet, Hashtable result, ArrayList attributeList) {
      for (int i = 0; attributeList != null && i < attributeList.size(); i++) {
         try {
            Properties attributeProperties = (Properties)attributeList.get(i);
            Integer relationalType = (Integer)attributeProperties.get("RELATIONAL_TYPE");
            if (!relationalType.equals(new Integer(1))) {
               String columnName = attributeProperties.getProperty("ATTRIB_COLUMN_NAME");
               Integer attributeId = (Integer)attributeProperties.get("ATTRIB_ID");
               if (dataSet.getValue(columnName) != null) {
                  Object obj = dataSet.getValue(columnName);
                  result.put(attributeId, this.getUICustomizedValues(attributeId, obj));
               }
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }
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

   private void fillOnClickText(Hashtable result) {
      if (this.onClickText != null && !this.onClickText.equalsIgnoreCase("")) {
         String s = "";
         int from = 0;

         int index;
         for (index = -1; (index = this.onClickText.indexOf("{", from)) != -1; from++) {
            s = s + this.onClickText.substring(from, index);
            from = this.onClickText.indexOf("}", index);
            String ids = this.onClickText.substring(index + 1, from);
            String id = ids.substring(0, ids.indexOf(","));
            String tmp = (String)result.get(new Integer(id));
            s = s + ClientUtil.scriptEscape(tmp);
         }

         s = s + this.onClickText.substring(from);
         result.put("ONCLICK_TEXT", s);
      }
   }

   public void start(ArrayList attributeList, HttpServletRequest request, ReportBean bean) {
      try {
         HttpSession session = request.getSession();
         this.loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         String[] domainList = request.getParameterValues("domains");
         inputParams.put("domain", ClientUtil.getString(domainList));
         ArrayList containerList = this.getContainerList(request, bean);
         Hashtable dnDomainNameMap = (Hashtable)bean.get("dnDomainNameMap");
         bean.set("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.common.text.report_generated", null, domainList, dnDomainNameMap);
         AbstractListener.Action action = new AbstractListener.Action(this.loginId, containerList, attributeList, this, dnDomainNameMap);
         action.start();
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public void executeTask(ArrayList containerList, Hashtable dnDomainNameMap, Hashtable inputs) {
      try {
         this.errorMessage = null;
         reportLogger.log(Level.INFO, "Execute Task Started ");
         this.isCompleted = false;
         this.desc = MessageFormat.format(this.rb.getString("adssp.reports.common.text.report_generated"), dnDomainNameMap.get(containerList.get(0)));
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", (String)dnDomainNameMap.get(containerList.get(0)));
         reportProps.put("DESCRIPTION", this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         AbstractListener.Action action = new AbstractListener.Action(1L, containerList, this.getAttributeList(), this, dnDomainNameMap);
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var7) {
               var7.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.desc, this.loginId);
         reportLogger.log(Level.INFO, "Execute Task Completed ");
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public Integer getResultCount() {
      return this.errorMessage == null && this.resultTableName != null
         ? ReportHandler.getSIDReportCount(this.generationId, this.resultTableName)
         : new Integer(-1);
   }

   public Criteria getSIDCriteria(ReportBean bean) {
      return this.getSIDCriteria(bean, this.resultTableName);
   }

   public Criteria getSIDCriteria(ReportBean bean, String tableName) {
      Criteria crit = null;
      String selectAllUsers = (String)bean.get("selectAllUsers");
      ArrayList rejectedUsers = (ArrayList)bean.get("rejectedUsers");
      reportLogger.log(Level.INFO, "SELECT ALL USERS : " + selectAllUsers);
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

      reportLogger.log(Level.INFO, "CRIT for SELECT ALL USERS : " + crit);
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

   public class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private Hashtable dnDomainNameMap = null;
      private Long loginId = null;

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, Hashtable map) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = map;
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
               AbstractListener.this.queue.registerForUpdation(AbstractListener.this.baseTableName, AbstractListener.this.generationId, tableProps);
               AbstractListener.reportLogger.log(Level.INFO, "Getting the Empty Groups from the domain " + AbstractListener.this.domainName);
               AbstractListener.this.doAction(AbstractListener.this.domainName, this.loginId, dn, this.attributeList, this.listener);
               AbstractListener.this.updateQueue();
            } catch (NativeException var4) {
               AbstractListener.this.errorMessage = var4.getExceptionMsg();
            } catch (Exception var5) {
               var5.printStackTrace();
               AbstractListener.this.errorMessage = var5.getMessage();
            }
         }

         AbstractListener.reportLogger.log(Level.INFO, "Completed the Reports Count : " + AbstractListener.this.totalCount);
         AbstractListener.this.updatedCount = 0;
         AbstractListener.this.totalCount = 0;
         AbstractListener.this.completedAction();
      }
   }
}
