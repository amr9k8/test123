package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainDatas;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.UrlClicksHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseUtil;
import com.adventnet.sym.adsm.start.util.PortCheckerUtil;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class CommonUtil {
   private static Logger logger = Logger.getLogger("CommonUtil");
   private static Persistence persistence = null;
   private static Persistence persistenceLite = null;
   private static Persistence dbSyncPersistence = null;
   public static final String[] PURCHASE_TIME = new String[]{
      "adssp.common.layout.demo_quote.estimated_time.option1",
      "adssp.common.layout.demo_quote.estimated_time.option2",
      "adssp.common.layout.demo_quote.estimated_time.option3",
      "adssp.common.layout.demo_quote.estimated_time.option4",
      "adssp.common.layout.demo_quote.estimated_time.option5"
   };
   public static final String[] PRIMARY_OPTIONS = new String[]{"adssp.common.text.yes", "adssp.common.text.no"};
   public static final String[] NO_DOMAIN_USERS_OPTIONS = new String[]{"500", "1000", "1500", "2000", "3000", "5000"};
   public static final String SAME_SITE_NONE = "None";
   public static final String SESSION_COOKIE_NAME = "org.apache.catalina.SESSION_COOKIE_NAME";
   public static final String SSO_SESSION_COOKIE_NAME = "org.apache.catalina.authenticator.Constants.SSO_SESSION_COOKIE_NAME";
   public static final String ADSSP_TFA_COOKIE_NAME = "ADSSPTFA";
   public static final String ADSSP_SSO_MFA_COOKIE_NAME = "ADSSPSSOMFA";
   private static final String DEMO_QUOTE_STATUS = "DEMO_QUOTE_STATUS";
   private static final String DEMO_QUOTE_TIME = "DEMO_QUOTE_TIME";

   public static Logger getDefaultLogger() {
      return Logger.getLogger("SSPLogger");
   }

   public static Persistence getPersistence(boolean... flags) {
      if (flags.length > 0 && flags[0]) {
         if (dbSyncPersistence != null) {
            return dbSyncPersistence;
         }

         try {
            dbSyncPersistence = (Persistence)BeanUtil.lookup("DBSyncPersistence");
            return dbSyncPersistence;
         } catch (Exception var3) {
            logger.log(Level.SEVERE, "Exception in BeanUtil.lookup::DBSyncPersistence", (Throwable)var3);
         }
      }

      if (persistence != null) {
         return persistence;
      } else {
         try {
            persistence = (Persistence)BeanUtil.lookup("Persistence");
            return persistence;
         } catch (Exception var2) {
            logger.log(Level.SEVERE, "Exception in BeanUtil.lookup::getPersistence", (Throwable)var2);
            return null;
         }
      }
   }

   public static ReadOnlyPersistence getCachedPersistence() throws Exception {
      try {
         return (ReadOnlyPersistence)BeanUtil.lookup("PureCachedPersistence");
      } catch (Exception var1) {
         var1.printStackTrace();
         return null;
      }
   }

   public static Persistence getPersistenceLite() {
      if (persistenceLite != null) {
         return persistenceLite;
      } else {
         try {
            persistenceLite = (Persistence)BeanUtil.lookup("PersistenceLite");
            return persistenceLite;
         } catch (Exception var1) {
            var1.printStackTrace();
            return null;
         }
      }
   }

   public static Row getRowObject(Hashtable prop, String[] propArray, String tableName) {
      Row row = new Row(tableName);
      return updateRow(row, prop, propArray);
   }

   public static KeyPair keyPairGeneration(String algorithm, int keySize) throws NoSuchAlgorithmException {
      KeyPairGenerator keyGen = KeyPairGenerator.getInstance(algorithm);
      keyGen.initialize(keySize);
      return keyGen.generateKeyPair();
   }

   public static Row updateRow(Row row, Hashtable prop, String[] propArray) {
      for (int i = 0; i < propArray.length; i++) {
         if (prop.get(propArray[i]) != null) {
            row.set(propArray[i], prop.get(propArray[i]));
         } else {
            row.set(propArray[i], "Not Set");
         }
      }

      return row;
   }

   public static String getURL(String user) {
      return getURL(user, true);
   }

   public static String getURL(String user, boolean clicks) {
      String url = "";
      String usageStatistics = ADSSPPersUtil.getSyMParameter("USAGE_STATISTICS");
      if (clicks && !user.equals("R") && (usageStatistics == null || usageStatistics.equals("true"))) {
         url = url + "clicks=" + UrlClicksHandler.getInstance().getString() + "&";
      }

      String fileHome = System.getProperty("server.home") + File.separator + "conf";
      String installTime = "000000";

      try {
         File installFile = new File(fileHome + File.separator + "customerInfo.txt");
         if (installFile.exists()) {
            Properties installProp = new Properties();
            installProp.load(new FileInputStream(installFile));
            installTime = installProp.getProperty("InstallationTime");
         }
      } catch (Exception var8) {
         System.err.println("Problem in getting install time");
      }

      if (user.equals("R")) {
         if (usageStatistics == null || usageStatistics.equals("true")) {
            url = url + "ry=a&fi=96&pi=51&it=" + installTime;
         }
      } else if (user.equals("T")) {
         url = url + "ry=b&fi=96&pi=51&it=" + installTime;
      } else if (user.equals("F")) {
         url = url + "ry=c&fi=96&pi=51&it=" + installTime;
      }

      Properties pdtDetails = LicenseUtil.getProductDetails();
      return url + "&bn=" + pdtDetails.getProperty("product.build_number");
   }

   public static Row updateRow(Row row, Hashtable prop) {
      Enumeration e = prop.keys();

      while (e.hasMoreElements()) {
         String key = (String)e.nextElement();
         row.set(key, prop.get(key));
      }

      return row;
   }

   public static Row updateRow(Row row, Properties prop) {
      return updateRow(row, (Hashtable)prop);
   }

   public static ArrayList getList(DataObject obj, String[] propArray, String tableName) {
      ArrayList list = new ArrayList();

      try {
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();

            for (String s : propArray) {
               if (r.get(s) != null) {
                  p.put(s, r.get(s));
               }
            }

            list.add(p);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return list;
   }

   public static ArrayList getList(DataObject obj, String tableName) {
      ArrayList list = new ArrayList();

      try {
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();
            List columnNames = r.getColumns();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName).toString());
               }
            }

            list.add(p);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return list;
   }

   public static Properties getProperties(DataObject obj, String tableName) {
      Properties p = new Properties();

      try {
         Row r = obj.getRow(tableName);
         if (r != null) {
            List columnNames = r.getColumns();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName));
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return p;
   }

   public static void changeJapaneseKey() {
      try {
         DataObject object = getPersistence().get("ADSLicenseExpiration", (Criteria)null);
         if (!object.isEmpty()) {
            Iterator itr = object.getRows("ADSLicenseExpiration");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String keyvalue = (String)row.get("CONTENT");
               if (!keyvalue.contains("_jp")) {
                  row.set("CONTENT", keyvalue + "_jp");
                  object.updateRow(row);
               }
            }
         }

         getPersistence().update(object);
         String[] reqKeys = new String[]{
            "ads.mail.license.yet_to_expire", "ads.mail.license.expires_today", "ads.mail.license.expires_tomorrow", "ads.mail.license.expired"
         };
         Criteria crit = new Criteria(Column.getColumn("ADSHtmlTemplateConfig", "KEY_NAME"), reqKeys, 8);
         DataObject doObj = getPersistence().get("ADSHtmlTemplateConfig", crit);
         if (!doObj.isEmpty()) {
            Iterator itr = doObj.getRows("ADSHtmlTemplateConfig");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String keyvalue = (String)row.get("KEY_NAME");
               if (!keyvalue.contains("_jp")) {
                  row.set("KEY_NAME", keyvalue + "_jp");
                  doObj.updateRow(row);
               }
            }
         }

         getPersistence().update(doObj);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static String getDomainTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainTableName");
      if (str == null) {
         String sidTableName = domainName.toUpperCase();
         StringBuffer buf = new StringBuffer();

         for (int i = 0; i < sidTableName.length(); i++) {
            if (sidTableName.charAt(i) != '-' && sidTableName.charAt(i) != '.') {
               buf.append(sidTableName.charAt(i));
            } else {
               buf.append("_");
            }
         }

         str = getValidName(buf.toString());
         DomainDatas.getInstance().setValue(domainName, "domainTableName", str);
      }

      return str;
   }

   public static String getDomainUserTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainUserTableName");
      if (str == null) {
         str = getDomainTableName(domainName) + "_Users";
         DomainDatas.getInstance().setValue(domainName, "domainUserTableName", str);
      }

      return str;
   }

   public static String getDomainComputerTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainComputerTableName");
      if (str == null) {
         str = getDomainTableName(domainName) + "_Computers";
         DomainDatas.getInstance().setValue(domainName, "domainComputerTableName", str);
      }

      return str;
   }

   public static String getDomainGroupTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainGroupTableName");
      if (str == null) {
         str = getDomainTableName(domainName) + "_Groups";
         DomainDatas.getInstance().setValue(domainName, "domainGroupTableName", str);
      }

      return str;
   }

   public static Long getFileTimeFromSystemTime(Long systemTime) {
      Calendar calendar = Calendar.getInstance();
      calendar.set(1600, 11, 31, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return (systemTime - millis) * 10000L;
   }

   public static Long getSystemTimeFromFileTime(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      calendar.set(1600, 11, 31, 24, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static Long getDateFromFileTime(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      calendar.set(1601, 0, 1, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static Long getTimeForPwdProp(Long fileTime) {
      Long systemTime = fileTime / 10000L;
      Calendar calendar = Calendar.getInstance();
      calendar.set(1601, 0, 1, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return systemTime + millis;
   }

   public static String getLicenseProperty(String module, String property) {
      return LicenseManager.getInstance().getLicenseProperty(module, property);
   }

   public static Hashtable getPackageDetails(String serverPath) {
      Hashtable pkgDetails = new Hashtable();

      try {
         String fileHome = serverPath + File.separator + "conf";
         Properties installProp = new Properties();
         File installFile = new File(fileHome + File.separator + "AgentPackage.conf");
         if (installFile.exists()) {
            installProp.load(new FileInputStream(installFile));
            String packageVersion = installProp.getProperty("gina.package.version");
            String macPackageVersion = installProp.getProperty("mac.package.version");
            pkgDetails.put("GinaAgentVersion", packageVersion);
            pkgDetails.put("MacAgentVersion", macPackageVersion);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return pkgDetails;
   }

   public static String getServerURL(String serverInstallPath) {
      String webServerPortFile = serverInstallPath + "\\conf\\server.xml";
      String hostName = SDInstallUtil.getWebServerAddr(webServerPortFile);
      PortCheckerUtil pchutil = new PortCheckerUtil(webServerPortFile);
      String contextPathName = pchutil.getContextPathName(webServerPortFile);
      int portNo = SDInstallUtil.getWebServerPort(webServerPortFile);
      if (hostName.equalsIgnoreCase("localhost")) {
         try {
            InetAddress i = InetAddress.getLocalHost();
            hostName = i.getHostName();
         } catch (Exception var7) {
            var7.printStackTrace();
         }
      }

      String serverURL = "http://" + hostName + ":" + portNo;
      if (contextPathName != null && !contextPathName.equals("")) {
         serverURL = serverURL + contextPathName;
      } else {
         serverURL = serverURL + "/";
      }

      return serverURL;
   }

   public static String getFormattedString(String string) {
      byte[] bs = string.getBytes();
      StringBuilder builder = new StringBuilder();

      for (int i = 0; i < bs.length; i++) {
         byte b = bs[i];
         if (b == 92) {
            builder.append("\\\\");
         } else if (b == 9) {
            builder.append("\\t");
         } else if (b == 10) {
            builder.append("\\n");
         } else if (b == 13) {
            builder.append("\\r");
         } else if (b == 12) {
            builder.append("\\f");
         } else if (b == 8) {
            builder.append("\\b");
         } else {
            builder.append((char)b);
         }
      }

      return builder.toString();
   }

   public static void resetValues() {
      LicenseManager.getInstance().resetValues();
   }

   public static long getNoOfDays(Long longObj) {
      longObj = getTimeForPwdProp(longObj);
      Calendar currDate = Calendar.getInstance();
      currDate.setTimeInMillis(System.currentTimeMillis());
      Calendar laterDate = new GregorianCalendar();
      laterDate.set(currDate.get(1), currDate.get(2), currDate.get(5), 0, 0, 0);
      Calendar setDate = Calendar.getInstance();
      setDate.setTimeInMillis(longObj);
      Calendar earlierDate = new GregorianCalendar();
      earlierDate.set(setDate.get(1), setDate.get(2), setDate.get(5), 0, 0, 0);
      long duration = laterDate.getTimeInMillis() - earlierDate.getTimeInMillis();
      return (duration + 3600000L) / 86400000L;
   }

   public static String escapeDN(String string) {
      String[] DN_ESCAPE_CHARECTERS = new String[]{"/"};
      return string == null ? null : escapeString(string, DN_ESCAPE_CHARECTERS);
   }

   public static String escapeString(String string, String[] escapeChars) {
      String escapedString = string;

      for (String s : escapeChars) {
         if (escapedString.contains(s)) {
            if (s.equalsIgnoreCase("\\")) {
               escapedString = escapedString.replaceAll("\\\\", "\\\\\\\\");
            } else {
               escapedString = escapedString.replaceAll(s, "\\\\" + s);
            }
         }
      }

      return escapedString;
   }

   public static String escapeSpecialCharacters(String string) {
      return StrUtil.ldapEscape(string);
   }

   public static String deEscapeString(String string, String[] escapeChars) {
      String escapedString = string;

      for (int i = 0; i < escapedString.length(); i++) {
         Character sp = escapedString.charAt(i);
         if (sp.equals('\\')) {
            escapedString = escapedString.replace("\\", "");
         }
      }

      System.out.println("De Escaped String : " + escapedString);
      return escapedString;
   }

   public static ArrayList getDomainUserDetails(String domain) {
      ArrayList aL = new ArrayList();

      try {
         String DOMAIN_CONFIG_TBL_NAME = "ADSMDomainConfiguration";
         Criteria criteria = new Criteria(Column.getColumn(DOMAIN_CONFIG_TBL_NAME, "DOMAIN_NAME"), domain, 0, false);
         DataObject dataObject = getPersistence().get(DOMAIN_CONFIG_TBL_NAME, criteria);
         Iterator iterator = dataObject.getRows(DOMAIN_CONFIG_TBL_NAME);
         Row row = (Row)iterator.next();
         String user = (String)row.get("USER_NAME");
         aL.add(user);
         String sPassword = (String)row.get("PASSWORD");
         aL.add(sPassword);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in getDomainUserDetails ");
         var9.printStackTrace();
      }

      return aL;
   }

   public static String getSystemTimeFormat(Long systemTime) {
      String timeFormat = "-NA-";

      try {
         SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy hh:mm:ss a");
         if (systemTime != 0L) {
            timeFormat = sdf.format(new Date(systemTime));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return timeFormat;
   }

   public static int getInstalledMachineCount() {
      return GinaReportUtil.getTotalSuccessInstallCount();
   }

   public static String getDomainNameFromDNS(String dnsName) {
      String tableName = "ADSMDomainConfiguration";

      try {
         Table table = Table.getTable(tableName);
         SelectQuery sq = new SelectQueryImpl(table);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), dnsName, 0, false);
         sq.setCriteria(criteria);
         DataObject dataObject = getPersistence().get(sq);
         if (dataObject.containsTable(tableName)) {
            Row row = dataObject.getFirstRow(tableName);
            return (String)row.get("DOMAIN_NAME");
         } else {
            return null;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         return new String();
      }
   }

   public static String getDomainFunctionalLevel(String domainName, Long loginId) {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId, null);
         return domainDetails.getProperty("DOMAIN_FUNCTIONAL_LEVEL");
      } catch (Exception var3) {
         var3.printStackTrace();
         return null;
      }
   }

   public static Long getAccountId(String loginName, String serviceName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false);
      criteria = criteria.and(Column.getColumn("AaaService", "NAME"), serviceName, 0, false);
      DataObject dobj = null;

      try {
         dobj = DataAccess.get("AaaAccount", criteria);
      } catch (Exception var5) {
         throw new DataAccessException("Exception occured while fetching dataobject", var5);
      }

      Row accRow = dobj.getFirstRow("AaaAccount");
      return (Long)accRow.get("ACCOUNT_ID");
   }

   public static void deleteFiles(String path) {
      try {
         File direc = new File(path);
         File[] files = direc.listFiles();

         for (int i = 0; i < files.length; i++) {
            if (files[i].isFile()) {
               boolean deleted = files[i].delete();
               if (!deleted) {
                  logger.log(Level.INFO, "Error occurred while deleting the file :: " + files[i].getName());
               }
            }
         }

         direc.delete();
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error occurred while deleting :: " + var5);
      }
   }

   public static void executeCommand(String[] dumpcmd) throws Exception {
      boolean flag = false;
      Process p = Runtime.getRuntime().exec(dumpcmd);
      p.waitFor();
      BufferedReader in = new BufferedReader(new InputStreamReader(p.getErrorStream()));

      for (String line = in.readLine(); line != null; flag = true) {
         logger.log(Level.INFO, line);
         line = in.readLine();
      }

      if (flag) {
         throw new Exception("Unable to execute " + dumpcmd);
      }
   }

   public static void zip(String path) {
      int BUFFER = 2048;
      BufferedInputStream origin = null;
      FileOutputStream dest = null;
      ZipOutputStream output = null;
      FileInputStream fi = null;

      try {
         String zipfile = path + ".zip";
         dest = new FileOutputStream(zipfile);
         output = new ZipOutputStream(new BufferedOutputStream(dest));
         byte[] data = new byte[2048];
         File f = new File(path);
         String[] files = f.list();
         File[] f1 = f.listFiles();

         for (int i = 0; i < files.length; i++) {
            if (f1[i].isFile()) {
               logger.log(Level.INFO, "Adding to Zip: " + files[i]);
               fi = new FileInputStream(f1[i]);
               origin = new BufferedInputStream(fi, 2048);
               ZipEntry entry = new ZipEntry(files[i]);
               output.putNextEntry(entry);

               int count;
               while ((count = origin.read(data, 0, 2048)) != -1) {
                  output.write(data, 0, count);
               }

               fi.close();
               origin.close();
            }
         }

         output.close();
      } catch (Exception var34) {
         logger.log(Level.INFO, "Error occurred while zipping:" + var34);
         var34.printStackTrace();
      } finally {
         try {
            output.close();
         } catch (Exception var33) {
            var33.printStackTrace();
         }

         try {
            origin.close();
         } catch (Exception var32) {
            var32.printStackTrace();
         }

         try {
            dest.close();
         } catch (Exception var31) {
            var31.printStackTrace();
         }

         try {
            fi.close();
         } catch (Exception var30) {
            var30.printStackTrace();
         }
      }
   }

   public static boolean isMSSQL() {
      String dbName = PersistenceInitializer.getConfigurationValue("DBName");
      return dbName.equalsIgnoreCase("MSSQL");
   }

   public static boolean isMySQL4() {
      Connection connection = null;
      boolean isMySQL4 = false;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         DatabaseMetaData dbm = connection.getMetaData();
         int dbVersion = dbm.getDatabaseMajorVersion();
         String dbName = dbm.getDatabaseProductName();
         logger.log(Level.INFO, "DB NAME : VERSION :::::::::::::::: " + dbName + ":" + dbVersion);
         if ("MySQL".equalsIgnoreCase(dbName) && dbVersion < 5) {
            isMySQL4 = true;
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      return isMySQL4;
   }

   public static String getValidName(String name) {
      try {
         if (Character.isDigit(name.charAt(0))) {
            String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
            if (!dbServerName.equalsIgnoreCase("mysql")) {
               name = "_" + name;
            }
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return name;
   }

   public static void writeToFile(String fileName, String key, String value, boolean overWrite) {
      Properties props = new Properties();
      props.setProperty(key, value);
      writePropsToFile(fileName, props, overWrite);
   }

   public static void writePropsToFile(String fileName, Properties props, boolean overWrite) {
      logger.log(Level.INFO, "fileName : " + fileName + "\t Props : " + props);
      OutputStream out = null;

      try {
         File file = new File(fileName);
         if (file.exists()) {
            out = new FileOutputStream(fileName, !overWrite);
            Enumeration e = props.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String configLine = "\n" + key + "=" + props.getProperty(key);
               out.write(configLine.getBytes());
            }

            return;
         }

         logger.log(Level.INFO, "File not found : " + fileName);
      } catch (Exception var17) {
         var17.printStackTrace();
         return;
      } finally {
         try {
            if (out != null) {
               out.close();
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         }
      }
   }

   public static void generateQrForSettingsConfiguration() {
      Boolean isMobileAccessHidden = Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("HIDE_MACCESS_BUTTON"));
      if (!isMobileAccessHidden) {
         Properties prop = new Properties();
         AgentSchedulerUtil.getAccessURLProperties(prop);
         String serverName = prop.get("SERVER_NAME").toString();
         String contextPath = "";
         contextPath = prop.get("CONTEXT") != null ? (String)prop.get("CONTEXT") : null;
         if (contextPath == null || contextPath.equals("")) {
            contextPath = getContextPathFromServerXml();
         }

         contextPath = contextPath != null ? contextPath.trim() : "";
         serverName = serverName + contextPath;
         String serverAccessURL = "adsspsettings://settings?serverName="
            + serverName
            + "&serverPort="
            + prop.get("PORT_NO")
            + "&serverProtocol="
            + prop.getProperty("PROTOCOL");
         String imageDir = System.getProperty("server.home") + File.separator + "webapps" + File.separator + "adssp" + File.separator + "temp" + File.separator;
         String qrName = "adssp-settings-qr.png";
         int size = 140;
         generateQRCode(serverAccessURL, qrName, imageDir, size);
      }
   }

   private static void createFolder(String dir) {
      File folder = new File(dir);
      if (!folder.exists()) {
         folder.mkdir();
      }
   }

   private static void generateQRCode(String qrContent, String imageName, String imgLocation, int qrSize) {
      String filePath = imgLocation + imageName;
      String fileType = "png";
      String data = "";

      try {
         createFolder(imgLocation);
         File myFile = new File(filePath);
         data = new String(qrContent.getBytes(), "UTF8");
         Hashtable hintMap = new Hashtable();
         hintMap.put(EncodeHintType.CHARACTER_SET, "UTF-8");
         hintMap.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.L);
         new QRCodeWriter();
         BitMatrix matrix = encode(data, BarcodeFormat.QR_CODE, qrSize, qrSize, hintMap);
         int width = matrix.getWidth();
         BufferedImage image = new BufferedImage(width, width, 1);
         image.createGraphics();
         Graphics2D graphics = (Graphics2D)image.getGraphics();
         graphics.setColor(Color.WHITE);
         graphics.fillRect(0, 0, width, width);
         graphics.setColor(Color.BLACK);

         for (int y = 0; y < width; y++) {
            for (int x = 0; x < width; x++) {
               if (matrix.get(y, x)) {
                  graphics.fillRect(y, x, 1, 1);
               }
            }
         }

         ImageIO.write(image, "png", myFile);
      } catch (WriterException var16) {
         var16.printStackTrace();
      } catch (IOException var17) {
         var17.printStackTrace();
      }
   }

   public static String getContextPathFromServerXml() {
      String productInstallPath = System.getProperty("server.home");
      String webServerPortFile = productInstallPath + "\\conf\\server.xml";
      return SDInstallUtil.getContextPathName(webServerPortFile);
   }

   public static BitMatrix encode(String contents, BarcodeFormat format, int width, int height, Hashtable hints) throws WriterException {
      if (contents.length() == 0) {
         throw new IllegalArgumentException("Found empty contents");
      } else if (format != BarcodeFormat.QR_CODE) {
         throw new IllegalArgumentException("Can only encode QR_CODE, but got " + format);
      } else if (width >= 0 && height >= 0) {
         ErrorCorrectionLevel errorCorrectionLevel = ErrorCorrectionLevel.L;
         int quietZone = 1;
         if (hints != null) {
            ErrorCorrectionLevel requestedECLevel = (ErrorCorrectionLevel)hints.get(EncodeHintType.ERROR_CORRECTION);
            if (requestedECLevel != null) {
               errorCorrectionLevel = requestedECLevel;
            }
         }

         QRCode code = Encoder.encode(contents, errorCorrectionLevel, hints);
         return renderResult(code, width, height, quietZone);
      } else {
         throw new IllegalArgumentException("Requested dimensions are too small: " + width + 'x' + height);
      }
   }

   private static BitMatrix renderResult(QRCode code, int width, int height, int quietZone) {
      ByteMatrix input = code.getMatrix();
      if (input == null) {
         throw new IllegalStateException();
      } else {
         int inputWidth = input.getWidth();
         int inputHeight = input.getHeight();
         int qrWidth = inputWidth + quietZone * 2;
         int qrHeight = inputHeight + quietZone * 2;
         int outputWidth = Math.max(width, qrWidth);
         int outputHeight = Math.max(height, qrHeight);
         int multiple = Math.min(outputWidth / qrWidth, outputHeight / qrHeight);
         int leftPadding = (outputWidth - inputWidth * multiple) / 2;
         int topPadding = (outputHeight - inputHeight * multiple) / 2;
         BitMatrix output = new BitMatrix(outputWidth, outputHeight);
         int inputY = 0;

         for (int outputY = topPadding; inputY < inputHeight; outputY += multiple) {
            int inputX = 0;

            for (int outputX = leftPadding; inputX < inputWidth; outputX += multiple) {
               if (input.get(inputX, inputY) == 1) {
                  output.setRegion(outputX, outputY, multiple, multiple);
               }

               inputX++;
            }

            inputY++;
         }

         return output;
      }
   }

   public static ArrayList jsonArrayToArrayList(JSONArray arr) {
      ArrayList list = new ArrayList();

      try {
         for (int i = 0; i < arr.length(); i++) {
            list.add(arr.get(i));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return list;
   }

   public static Map getHostDetails(HttpServletRequest request, String input) {
      String host = input;
      String ip = input;
      Map result = new HashMap();
      HttpSession session = request.getSession();
      String hostName = (String)session.getAttribute("HOST_NAME");
      String ipAddress = (String)session.getAttribute("IP_ADDRESS");
      if (hostName != null && !hostName.equals("") && ipAddress != null && !ipAddress.equals("")) {
         result.put("ip", ipAddress);
         result.put("host", hostName);
         return result;
      } else {
         try {
            InetAddress addr = InetAddress.getByName(input);
            if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress()) {
               host = addr.getCanonicalHostName();
               ip = addr.getHostAddress();
            } else {
               addr = InetAddress.getLocalHost();
               host = addr.getCanonicalHostName();
               ip = "127.0.0.1";
            }
         } catch (Exception var12) {
            var12.printStackTrace();
         } finally {
            result.put("ip", ip);
            result.put("host", host);
            session.setAttribute("HOST_NAME", host);
            session.setAttribute("IP_ADDRESS", ip);
         }

         return result;
      }
   }

   public static Map getHostDetails(String input) {
      String host = input;
      String ip = input;
      Map result = new HashMap();

      try {
         InetAddress addr = InetAddress.getByName(input);
         if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress()) {
            host = addr.getCanonicalHostName();
            ip = addr.getHostAddress();
         } else {
            host = InetAddress.getLocalHost().getCanonicalHostName();
            ip = "127.0.0.1";
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      } finally {
         result.put("ip", ip);
         result.put("host", host);
      }

      return result;
   }

   public static String getIPAddress(HttpServletRequest request) {
      String ipAddress = request.getHeader("X-FORWARDED-FOR") != null ? request.getHeader("X-FORWARDED-FOR") : request.getRemoteAddr();

      try {
         if (ipAddress.contains(",")) {
            Pattern commaSeparatedValuesPattern = Pattern.compile("\\s*,\\s*");
            String[] remoteIpHeaderValue = commaSeparatedValuesPattern.split(ipAddress);
            ipAddress = remoteIpHeaderValue[0];
         }

         String ipv4Pattern = "((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])):(\\d+)\\s*";
         Pattern VALID_IPV4_PATTERN = null;
         VALID_IPV4_PATTERN = Pattern.compile(ipv4Pattern, 2);
         Matcher mp = VALID_IPV4_PATTERN.matcher(ipAddress);
         if (mp.matches()) {
            ipAddress = mp.group(1);
         }

         InetAddress inetAddr = InetAddress.getByName(ipAddress);
         if (inetAddr.isLoopbackAddress()) {
            ipAddress = request.getRemoteAddr();
         }
      } catch (Exception var6) {
         ipAddress = request.getRemoteAddr();
         var6.printStackTrace();
      }

      return ipAddress;
   }

   public static List getAllCountries() {
      String[] countries = Locale.getISOCountries();
      List countryList = new ArrayList();

      for (int i = 0; i < countries.length; i++) {
         Locale locale = new Locale("en", countries[i]);
         countryList.add(locale.getDisplayCountry());
      }

      Collections.sort(countryList);
      return countryList;
   }

   public static void updateDemoQuoteStatus(int status) {
      try {
         ADSSPPersUtil.updateSyMParameter("DEMO_QUOTE_STATUS", String.valueOf(status));
         ADSSPPersUtil.updateSyMParameter("DEMO_QUOTE_TIME", String.valueOf(System.currentTimeMillis()));
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static JSONObject getDemoQuoteProperties(Long loginID, HttpServletRequest request) {
      JSONObject demoQuoteProps = new JSONObject();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         String demoQuoteStatus = ADSSPPersUtil.getSyMParameter("DEMO_QUOTE_STATUS");
         String installTimeStr = ADSSPPersUtil.getSyMParameter("INSTALL_TIME");
         if (demoQuoteStatus == null) {
            updateDemoQuoteStatus(CommonUtil.DEMO_QUOTE_STATE.DEMO_QUOTE_NONE.ordinal());
            demoQuoteStatus = ADSSPPersUtil.getSyMParameter("DEMO_QUOTE_STATUS");
         }

         int status = Integer.valueOf(demoQuoteStatus);
         Long demoQuoteTime = Long.valueOf(ADSSPPersUtil.getSyMParameter("DEMO_QUOTE_TIME"));
         Long installTime = System.currentTimeMillis();
         if (installTimeStr != null) {
            installTime = Long.valueOf(installTimeStr);
         }

         Long currentTime = System.currentTimeMillis();
         Long dateDiff = currentTime - installTime;
         float fDays = (float)(dateDiff / 86400000L);
         long noOfDays = (long)fDays;
         boolean showPriceQuote = false;
         boolean showForm = true;
         boolean showExtendTrial = false;
         if (noOfDays > 15L) {
            showPriceQuote = true;
         }

         String licenseMsg = LicenseUtil.getLicenseStatus(request);
         List sspRoles = TechnicianUtil.getRolesForId(loginID);
         if (!sspRoles.contains("Operator") && LicenseManager.getInstance().isTrial()) {
            if (status != CommonUtil.DEMO_QUOTE_STATE.DEMO_QUOTE_NONE.ordinal()) {
               dateDiff = currentTime - demoQuoteTime;
               fDays = (float)(dateDiff / 86400000L);
               long noDays = (long)fDays;
               showForm = false;
               if (noDays >= 2L
                  && (
                     status == CommonUtil.DEMO_QUOTE_STATE.DEMO_REJECTED.ordinal()
                        || status == CommonUtil.DEMO_QUOTE_STATE.QUOTE_REJECTED.ordinal()
                        || status == CommonUtil.DEMO_QUOTE_STATE.DEMO_ACCEPT.ordinal()
                  )) {
                  showPriceQuote = true;
                  showForm = true;
                  if (status == CommonUtil.DEMO_QUOTE_STATE.DEMO_REJECTED.ordinal() && noOfDays <= 15L) {
                     showPriceQuote = false;
                  }
               }
            }
         } else if (sspRoles.contains("Operator") || noOfDays <= 30L || noOfDays > 45L || !LicenseUtil.isTrialExpired()) {
            showForm = false;
         } else if (status != CommonUtil.DEMO_QUOTE_STATE.EXTEND_TRIAL_REJECTED.ordinal()
            && status != CommonUtil.DEMO_QUOTE_STATE.EXTEND_TRIAL_ACCEPT.ordinal()) {
            showExtendTrial = true;
            showForm = true;
         }

         demoQuoteProps.put("ShowForm", showForm);
         demoQuoteProps.put("ShowPriceQuote", showPriceQuote);
         demoQuoteProps.put("ShowExtendTrial", showExtendTrial);
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return demoQuoteProps;
   }

   public static void setHttpOnly(HttpServletResponse response, String cookieName) {
      if (response.containsHeader("Set-Cookie") && !"false".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("ENABLE_HTTPONLY", true))) {
         Collection<String> head = response.getHeaders("Set-Cookie");
         Object[] headers = head.toArray();
         boolean isCookieModified = false;

         for (int i = 0; i < headers.length; i++) {
            String cookieObject = String.valueOf(headers[i]);
            if (cookieObject.contains(cookieName)) {
               response.setHeader("Set-Cookie", cookieObject + "; HttpOnly; SameSite = Strict");
               isCookieModified = true;
               head.remove(cookieObject);
               break;
            }
         }

         if (isCookieModified && head.size() > 0) {
            for (Object h : head) {
               response.addHeader("Set-Cookie", String.valueOf(h));
            }
         }
      }
   }

   public static void setSamesite(HttpServletResponse response, String cookieName, String cookieValue) {
      Collection<String> head = response.getHeaders("Set-Cookie");
      Object[] headers = head.toArray();
      boolean isCookieModified = false;

      for (int i = 0; i < headers.length; i++) {
         String cookieObject = String.valueOf(headers[i]);
         if (cookieObject.contains(cookieName + "=")) {
            response.setHeader("Set-Cookie", cookieObject + ";Secure;SameSite = " + cookieValue);
            isCookieModified = true;
            head.remove(cookieObject);
            break;
         }
      }

      if (isCookieModified && head.size() > 0) {
         for (Object h : head) {
            response.addHeader("Set-Cookie", String.valueOf(h));
         }
      }
   }

   public static String replicateConfiguration(ArrayList configTables, String configIdCol, Long oldConfigId, Long newConfigId) {
      String status = "";
      String tempCritCol = configIdCol;

      for (int i = 0; i < configTables.size(); i++) {
         if (configTables.get(i).equals("SSPPolicies") || configTables.get(i).equals("SSPPolicyDetails")) {
            configIdCol = "POLICYCONFIG_ID";
         }

         ArrayList polRowVal = fetchConfigRecordValues((String)configTables.get(i), oldConfigId, configIdCol);
         status = createConfigRecord(polRowVal, (String)configTables.get(i), newConfigId, configIdCol);
         configIdCol = tempCritCol;
      }

      return status;
   }

   public static ArrayList fetchConfigRecordValues(String configTableName, Long configId, String configIdCol) {
      ArrayList al = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn(configTableName, configIdCol), configId, 0);
         DataObject obj = getPersistence().get(configTableName, crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(configTableName);

            while (it.hasNext()) {
               Properties prop = new Properties();
               Row row = (Row)it.next();
               if (row != null) {
                  List columnList = row.getColumns();

                  for (int j = 0; j < columnList.size(); j++) {
                     String column = (String)columnList.get(j);
                     String value = String.valueOf(row.get(column));
                     if (row.get(column) != null) {
                        String columnType = row.getColumnType(column);
                        Object columnValue = MetaDataUtil.convert(value, columnType);
                        prop.put(column, columnValue);
                     }
                  }

                  al.add(prop);
               }
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return al;
   }

   public static String createConfigRecord(ArrayList configValues, String configTableName, Long newConfigId, String configIdCol) {
      String status = "Success";

      try {
         DataObject dataObject = getPersistence().constructDataObject();

         for (int i = 0; i < configValues.size(); i++) {
            Row r = new Row(configTableName);
            Properties props = (Properties)configValues.get(i);
            Enumeration e = props.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               if ((!key.equals("CONDITION_ID") || !configTableName.equals("SSPPolicyLDAPCriteria"))
                  && (!key.equals("QUESTION_ID") && !key.equals("QUESTION_TYPE") || !configTableName.equals("SSPSecretQues"))
                  && (!key.equals("INSTANCE_ID") || !configTableName.equals("TASK_INPUT"))) {
                  if (key.equals(configIdCol)) {
                     r.set(key, newConfigId);
                  } else {
                     r.set(key, props.get(key));
                  }
               }
            }

            if (configTableName.equals("SSPSecretQues")) {
               r.set("POLICY_ID", newConfigId);
            }

            dataObject.addRow(r);
         }

         getPersistenceLite().add(dataObject);
      } catch (Exception var11) {
         status = "Failure";
         var11.printStackTrace();
      }

      return status;
   }

   public static enum DEMO_QUOTE_STATE {
      DEMO_QUOTE_NONE,
      DEMO_ACCEPT,
      DEMO_REJECTED,
      QUOTE_ACCEPT,
      QUOTE_REJECTED,
      EXTEND_TRIAL_ACCEPT,
      EXTEND_TRIAL_REJECTED;
   }
}
