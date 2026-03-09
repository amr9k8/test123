package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.usermanagement.AddUserHandler;
import com.adventnet.sym.adsm.common.server.usermanagement.UserMgmtUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.webclient.util.HtmlUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.beanutils.BeanUtils;
import org.apache.commons.beanutils.DynaClass;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.validator.DynaValidatorForm;

public class SelfServiceBean extends DynaValidatorForm {
   Logger out = Logger.getLogger("ADMangLogger");
   private AddUserListener addUserListener = null;
   public static String[] keyLdapNames = new String[]{
      "samAccountName", "userPrincipalName", "distinguishedName", "cn", "name", "givenName", "sn", "displayName", "canonicalName", "profilePath", "scriptPath"
   };
   private boolean privilege = true;
   private Long[] ids = null;
   private String privilegeId = "";

   public void saveUserDetails(HttpServletRequest request) throws Exception {
      this.setNamingAttributes(request);
      this.setSecurityAttributes(request);
      this.setPasswordAttributes(request);
      this.setTerminalAttributes(request);
      String mailEnabled = (String)this.get("mailEnabled");
      if (mailEnabled.equalsIgnoreCase("mailBox")) {
         this.setExchangeAttributes(request);
         this.setEmailProxyAddresses(request, mailEnabled);
      } else if (mailEnabled.equalsIgnoreCase("mail")) {
         this.setMailEnableAttributes(request);
         this.setEmailProxyAddresses(request, mailEnabled);
      }
   }

   public SelfServiceBean getClone(SelfServiceBean bean) {
      SelfServiceBean b = null;

      try {
         b = (SelfServiceBean)BeanUtils.cloneBean(bean);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return b;
   }

   public AddUserListener getListener() {
      return this.addUserListener;
   }

   public void setListener(AddUserListener addUserListener) {
      this.addUserListener = addUserListener;
   }

   public void reset(ActionMapping mapping, HttpServletRequest request) {
      String[] string = new String[]{
         "tsAllowLogOn",
         "tsInheritInitial",
         "tsDcDrives",
         "tsDcPrinters",
         "tsDcDedaultPrinter",
         "REQUIRE_AUTH",
         "DELIVER_AND_REDIRECT",
         "USE_DEFAULT_STORAGE",
         "HIDDEN_TO_ADDRESSLISTS",
         "header",
         "ME_REQUIRE_AUTH",
         "ME_HIDDEN_TO_ADDRESSLISTS",
         "ITERATE_NAMES",
         "INCLUDE_POLICIES",
         "ME_INCLUDE_POLICIES"
      };
      DynaClass dynaClass = this.getDynaClass();
      String beanName = dynaClass.getName();
      Map map = this.getMap();

      for (String string2 : string) {
         if (map.containsKey(string2)) {
            if (beanName.equalsIgnoreCase("UserTemplateBean")) {
               map.put(string2, false);
            } else {
               this.set(string2, false, true);
            }
         }
      }

      String methodToCall = request.getParameter("methodToCall");
      if (methodToCall != null && methodToCall.equalsIgnoreCase("savePermissions")) {
         String type = request.getParameter("type");
         if (type != null) {
            for (int i = 0; i < UserMgmtUtil.permTypes.length; i++) {
               if (UserMgmtUtil.permTypes[i].equalsIgnoreCase(type)) {
                  for (String s : UserMgmtUtil.permsCheckBoxes[i]) {
                     if (map.containsKey(s)) {
                        map.put(s, false);
                     }
                  }
               }
            }
         }
      }

      super.reset(mapping, request);
   }

   public void init(HttpServletRequest request, Properties domainProperties) {
      this.addUserListener = null;
   }

   public void setNamingAttributes(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Properties domainProps = null;
      String domainName = (String)session.getAttribute("userCreationDomain");
      if (domainName == null) {
         domainProps = DomainHandler.getSelectedDomain(loginId);
         domainName = domainProps.getProperty("DOMAIN_NAME");
      } else {
         domainProps = DomainHandler.getConfiguredValues(domainName, loginId);
      }

      String logonName = (String)this.get("LOGON_NAME");
      String upnSuffix = (String)this.get("UPN_SUFFIX");
      if (logonName != null && !logonName.equalsIgnoreCase("")) {
         this.set("LOGON_NAME", this.get("LOGON_NAME") + "@" + upnSuffix, false);
      }
   }

   public void setSecurityAttributes(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      ArrayList getUACList = new ArrayList();
      ArrayList setUACList = new ArrayList();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      List actionList = Arrays.asList(this.ids);
      String[] valArray = new String[]{"-1", "-1", "65536", "2", "128", "262144", "524288", "1048576", "2097152", "4194304"};
      ArrayList checkList = new ArrayList();

      for (int i = 0; i < UserMgmtUtil.unMatchAccountColumn.length; i++) {
         if (actionList.contains(UserMgmtUtil.unMatchAccountColumn[i])) {
            String val = valArray[i];
            if (!"-1".equals(val)) {
               checkList.add(valArray[i]);
            }
         }
      }

      String domainName = (String)session.getAttribute("userCreationDomain");
      if (domainName == null) {
         Properties domainProps = DomainHandler.getSelectedDomain(loginId);
         domainName = domainProps.getProperty("DOMAIN_NAME");
      }

      String userAccountControl = (String)this.get("userAccountControl");
      String preUserAccountControl = request.getParameter("preUserAccountControl");
      if (preUserAccountControl != null && !preUserAccountControl.equals("")) {
         StringTokenizer preTokenizer = new StringTokenizer(preUserAccountControl, ",");

         while (preTokenizer.hasMoreTokens()) {
            String temp = preTokenizer.nextToken();
            if (checkList.contains(temp)) {
               getUACList.add(temp);
            }
         }
      }

      boolean update = true;
      StringTokenizer tokenizer = new StringTokenizer(userAccountControl, ",");
      int uac = (Integer)this.get("ACCOUNT_STATUS");
      int uacNand = 0;

      while (tokenizer.hasMoreTokens()) {
         String temp = tokenizer.nextToken();
         if (!checkList.contains(temp)) {
            update = false;
            break;
         }

         setUACList.add(temp);
         if (!getUACList.contains(temp)) {
            uac += Integer.parseInt(temp);
         }
      }

      if (!getUACList.isEmpty()) {
         for (int j = 0; j < getUACList.size(); j++) {
            if (!setUACList.contains(getUACList.get(j))) {
               this.out.log(Level.INFO, "UAC TO BE REMOVED : " + getUACList.get(j));
               uacNand += Integer.parseInt((String)getUACList.get(j));
               uac -= Integer.parseInt((String)getUACList.get(j));
            }
         }

         this.set("NAND_ACCOUNT_STATUS", uacNand);
      }

      if (update) {
         this.set("ACCOUNT_STATUS", uac);
      }

      String passwdLastSet = (String)this.get("passwdLastSet");
      if (passwdLastSet.equals("0")) {
         this.set("PASSWORD_LAST_SET", 0L);
      } else {
         this.set("PASSWORD_LAST_SET", -1L);
      }

      String usrFlgString = (String)this.get("usrFlgString");
      if (!usrFlgString.equals("")) {
         Integer USER_FLAGS = Integer.parseInt(usrFlgString);
         this.set("USER_FLAGS", USER_FLAGS);
      }

      String accountExpiresStatus = (String)this.get("accountExpiresStatus");
      if (accountExpiresStatus.equalsIgnoreCase("endof")) {
         String dateString = (String)this.get("accountExpiresDate");
         if (!dateString.equals("")) {
            StringTokenizer dateTokenizer = new StringTokenizer(dateString, "/");
            int count = dateTokenizer.countTokens();
            int[] dateArray = new int[count];

            for (int ix = 0; ix < count; ix++) {
               dateArray[ix] = Integer.parseInt(dateTokenizer.nextToken());
            }

            Calendar calendar = Calendar.getInstance();
            calendar.set(dateArray[0], dateArray[1] - 1, dateArray[2], 0, 0, 0);
            calendar.set(14, 0);
            Long fileTime = CommonUtil.getFileTimeFromSystemTime(calendar.getTimeInMillis());
            this.set("ACCOUNT_EXPIRY_DATE", fileTime);
         }
      } else {
         this.set("ACCOUNT_EXPIRY_DATE", 0L);
      }

      String homeFolder = (String)this.get("homeFolder");
      if (homeFolder.equalsIgnoreCase("local")) {
         this.set("HOME_DRIVE", "");
         String localHomeDirectory = (String)this.get("localHomeDirectory");
         this.set("HOME_DIRECTORY", localHomeDirectory);
      } else {
         String networkHomeDirectory = (String)this.get("networkHomeDirectory");
         this.set("HOME_DIRECTORY", (String)this.get("networkHomeDirectory"));
      }

      Properties PRIMARY_GROUP = (Properties)this.get("PRIMARY_GROUP");
      ArrayList<Properties> MEMBER_OF = (ArrayList<Properties>)this.get("MEMBER_OF");
      if (!PRIMARY_GROUP.isEmpty() && !MEMBER_OF.isEmpty()) {
         int pgInd = 0;

         for (Properties properties : MEMBER_OF) {
            if (properties.equals(PRIMARY_GROUP)) {
               pgInd = MEMBER_OF.indexOf(properties);
            }
         }

         MEMBER_OF.remove(pgInd);
         String groupRID = PRIMARY_GROUP.getProperty("objectRID");
         this.set("PRIMARY_GROUP_ID", groupRID);
      } else {
         this.set("PRIMARY_GROUP_ID", null);
      }

      String logonSystems = (String)this.get("logonSystems");
      String logonToPermission = (String)this.get("logonToPermission");
      if (logonToPermission.equals("allComputers")) {
         this.set("LOGON_TO", "");
      } else {
         this.set("LOGON_TO", logonSystems);
      }
   }

   public void setPasswordAttributes(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      String domainName = (String)session.getAttribute("userCreationDomain");
      String PASSWORD_TYPE = (String)this.get("PASSWORD_TYPE");
      String PASSWORD = (String)this.get("PASSWORD");
      if (PASSWORD_TYPE.equalsIgnoreCase("generatepassword")) {
         Properties passwordProperties = (Properties)request.getSession().getAttribute("PasswordPolicy");
         if (passwordProperties == null) {
            passwordProperties = DomainHandler.getPolicies(domainName, loginId);
         }
      } else if (PASSWORD_TYPE.equalsIgnoreCase("ownpassword")) {
         if (request.getParameter("enterPassword") != null) {
            PASSWORD = request.getParameter("enterPassword");
         }
      } else if (PASSWORD_TYPE.equalsIgnoreCase("sameasusername")) {
         if (request.getParameter("SAM_ACCOUNT_NAME") != null) {
            PASSWORD = request.getParameter("SAM_ACCOUNT_NAME");
         }
      } else if (PASSWORD_TYPE.equalsIgnoreCase("blankpassword")) {
         this.set("PASSWORD", "");
      }

      if (!PASSWORD.equals("")) {
         this.set("PASSWORD", PASSWORD);
      }
   }

   public void setTerminalAttributes(HttpServletRequest request) throws Exception {
      String TS_REMOTE_HOME_DIRECTORY = (String)this.get("TS_REMOTE_HOME_DIRECTORY");
      if (TS_REMOTE_HOME_DIRECTORY.equalsIgnoreCase("0")) {
         this.set("TS_HOME_DIRECTORY", request.getParameter("localTsHomeDirectory"));
         this.set("TS_HOME_DRIVE", "Z:");
      } else {
         this.set("TS_HOME_DIRECTORY", request.getParameter("networkTsHomeDirectory"));
      }

      Boolean tsAllowLogOn = (Boolean)this.get("tsAllowLogOn");
      if (tsAllowLogOn) {
         this.set("TS_ALLOW_LOGON", "1");
      } else {
         this.set("TS_ALLOW_LOGON", "0");
      }

      Boolean tsInheritInitial = (Boolean)this.get("tsInheritInitial");
      if (tsInheritInitial) {
         this.set("TS_INHERIT_INITIAL_PROGRAM", "0");
      } else {
         this.set("TS_INHERIT_INITIAL_PROGRAM", "1");
      }

      Boolean tsDcDrives = (Boolean)this.get("tsDcDrives");
      if (tsDcDrives) {
         this.set("TS_DC_DRIVES", "1");
      } else {
         this.set("TS_DC_DRIVES", "0");
      }

      Boolean tsDcPrinters = (Boolean)this.get("tsDcPrinters");
      if (tsDcPrinters) {
         this.set("TS_DC_PRINTERS", "1");
      } else {
         this.set("TS_DC_PRINTERS", "0");
      }

      Boolean tsDcDedaultPrinter = (Boolean)this.get("tsDcDedaultPrinter");
      if (tsDcDedaultPrinter) {
         this.set("TS_DC_DEFAULT_PRINTER", "1");
      } else {
         this.set("TS_DC_DEFAULT_PRINTER", "0");
      }
   }

   public void setExchangeAttributes(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      String domainName = (String)session.getAttribute("userCreationDomain");
      String keepDelItemsDays = (String)this.get("keepDelItemsDays");
      Long days = Long.parseLong(keepDelItemsDays);
      this.set("KEEP_DELETED_ITEMS", days * 86400L);
      if (this.get("WARN_AT").equals("") && this.get("PROHIBIT_SEND_MESSAGES_AT").equals("") && this.get("PROHIBIT_SEND_REC_MESSAGES_AT").equals("")) {
         this.set("USE_DEFAULT_STORAGE", true);
      }

      String omaccess = (String)this.get("omaccess");
      String uis = (String)this.get("uis");
      String updNotify = (String)this.get("updNotify");
      String OMA = this.getOMAString(omaccess, uis, updNotify);
      this.set("OMA", OMA);
      String owaccess = (String)this.get("owaccess");
      String pop = (String)this.get("pop");
      String imap = (String)this.get("imap");
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      List actionList = Arrays.asList(this.ids);
      ArrayList checkList = new ArrayList();

      for (int i = 0; i < UserMgmtUtil.unMatchExchangeColumn.length; i++) {
         if (actionList.contains(UserMgmtUtil.unMatchExchangeColumn[i])) {
            checkList.add(UserMgmtUtil.unMatchExchangeColumn[i]);
         }
      }

      ArrayList<String> PROTOCOL_SETTINGS = this.getProtocolSettings(owaccess, pop, imap, checkList);
      this.set("PROTOCOL_SETTINGS", PROTOCOL_SETTINGS);
      String msgRestriction = (String)this.get("msgRestriction");
      ArrayList<Properties> ACCEPT_MESSAGES_FROM = new ArrayList<>();
      ArrayList<Properties> REJECT_MESSAGES_FROM = new ArrayList<>();
      String mRrecipientsDNString = (String)this.get("mRrecipientsDNString");
      StringTokenizer stringTokenizer = new StringTokenizer(mRrecipientsDNString, "||");
      ArrayList mRrecipientsDNList = new ArrayList();
      ArrayList mRrecipientsDisplayList = new ArrayList();
      if (msgRestriction.equalsIgnoreCase("onlyFrom")) {
         while (stringTokenizer.hasMoreTokens()) {
            Properties properties = new Properties();
            String dnString = stringTokenizer.nextToken();
            if (dnString.contains("&amp;")) {
               dnString = dnString.replaceAll("&amp;", "&");
            } else if (dnString.contains("&lt;")) {
               dnString = dnString.replaceAll("&lt;", "<");
            } else if (dnString.contains("&gt;")) {
               dnString = dnString.replaceAll("&gt;", ">");
            }

            properties.setProperty("Distinguished_Name", dnString);
            ACCEPT_MESSAGES_FROM.add(properties);
            mRrecipientsDNList.add(dnString);
            mRrecipientsDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, dnString));
         }
      } else if (msgRestriction.equalsIgnoreCase("fromExcept")) {
         while (stringTokenizer.hasMoreTokens()) {
            Properties properties = new Properties();
            String dnString = stringTokenizer.nextToken();
            if (dnString.contains("&amp;")) {
               dnString = dnString.replaceAll("&amp;", "&");
            } else if (dnString.contains("&lt;")) {
               dnString = dnString.replaceAll("&lt;", "<");
            } else if (dnString.contains("&gt;")) {
               dnString = dnString.replaceAll("&gt;", ">");
            }

            properties.setProperty("Distinguished_Name", dnString);
            REJECT_MESSAGES_FROM.add(properties);
            mRrecipientsDNList.add(dnString);
            mRrecipientsDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, dnString));
         }
      }

      this.set("mRrecipientsDNList", mRrecipientsDNList);
      this.set("mRrecipientsDisplayList", mRrecipientsDisplayList);
      ArrayList<Properties> SEND_ON_BEHALF = new ArrayList<>();
      String sobDNString = (String)this.get("sobDNString");
      StringTokenizer tokenizer = new StringTokenizer(sobDNString, "||");
      ArrayList sobDNList = new ArrayList();
      ArrayList sobDisplayList = new ArrayList();

      while (tokenizer.hasMoreTokens()) {
         Properties properties = new Properties();
         String dnString = tokenizer.nextToken();
         if (dnString.contains("&amp;")) {
            dnString = dnString.replaceAll("&amp;", "&");
         } else if (dnString.contains("&lt;")) {
            dnString = dnString.replaceAll("&lt;", "<");
         } else if (dnString.contains("&gt;")) {
            dnString = dnString.replaceAll("&gt;", ">");
         }

         properties.setProperty("Distinguished_Name", dnString);
         SEND_ON_BEHALF.add(properties);
         sobDNList.add(dnString);
         sobDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, dnString));
      }

      this.set("sobDNList", sobDNList);
      this.set("sobDisplayList", sobDisplayList);
      this.set("REJECT_MESSAGES_FROM", REJECT_MESSAGES_FROM);
      this.set("ACCEPT_MESSAGES_FROM", ACCEPT_MESSAGES_FROM);
      this.set("SEND_ON_BEHALF", SEND_ON_BEHALF);
      String forwardTo = (String)this.get("FORWARD_TO");
      if (!forwardTo.equals("")) {
         this.set("forwardToText", UserMgmtUtil.getMOBDisplayNameFromDN(domainName, forwardTo));
      }

      String submSize = (String)this.get("submSize");
      if (submSize.equals("default")) {
         this.set("OUT_MESSAGE_SIZE", "");
      }

      String delivSize = (String)this.get("delivSize");
      if (delivSize.equals("default")) {
         this.set("IN_MESSAGE_SIZE", "");
      }

      String recipLim = (String)this.get("recipLim");
      if (recipLim.equals("default")) {
         this.set("RECIPIENT_LIMITS", "");
      }
   }

   public void setEmailProxyAddresses(HttpServletRequest request, String mailEnabled) throws Exception {
      try {
         String formats = "";
         Boolean policyInclude = true;
         if (mailEnabled.equalsIgnoreCase("mailBox")) {
            formats = request.getParameter("formatsForProxies");
            policyInclude = (Boolean)this.get("INCLUDE_POLICIES");
         } else if (mailEnabled.equalsIgnoreCase("mail")) {
            formats = request.getParameter("meFormatsForProxies");
            policyInclude = (Boolean)this.get("ME_INCLUDE_POLICIES");
         }

         if (formats != null && !formats.equals("")) {
            StringTokenizer stringTokenizer = new StringTokenizer(formats, ";;");
            ArrayList EMAIL_PROXY_ADDRESSES = new ArrayList();

            while (stringTokenizer.hasMoreTokens()) {
               EMAIL_PROXY_ADDRESSES.add(stringTokenizer.nextToken());
            }

            this.set("EMAIL_PROXY_ADDRESSES", EMAIL_PROXY_ADDRESSES);
            if (!policyInclude) {
               this.set("MS_EXCH_EXCLUDE_POLICIES", "{26491CFC-9E50-4857-861B-0CB8DF22B5D7}");
            } else {
               this.set("MS_EXCH_EXCLUDE_POLICIES", "");
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   private String getOMAString(String omaccess, String uis, String updNotify) {
      if (omaccess.equalsIgnoreCase("omaEnable") && uis.equalsIgnoreCase("uisEnable") && updNotify.equalsIgnoreCase("updNotifyEnable")) {
         return "0";
      } else if (omaccess.equalsIgnoreCase("omaDisable") && uis.equalsIgnoreCase("uisEnable") && updNotify.equalsIgnoreCase("updNotifyEnable")) {
         return "2";
      } else if (omaccess.equalsIgnoreCase("omaEnable") && uis.equalsIgnoreCase("uisDisable")) {
         return "5";
      } else if (omaccess.equalsIgnoreCase("omaEnable") && uis.equalsIgnoreCase("uisEnable") && updNotify.equalsIgnoreCase("updNotifyDisable")) {
         return "1";
      } else if (omaccess.equalsIgnoreCase("omaDisable") && uis.equalsIgnoreCase("uisDisable")) {
         return "7";
      } else {
         return omaccess.equalsIgnoreCase("omaDisable") && uis.equalsIgnoreCase("uisEnable") && updNotify.equalsIgnoreCase("updNotifyDisable") ? "3" : "0";
      }
   }

   public ArrayList<String> getProtocolSettings(String owaccess, String pop, String imap) {
      List list = Arrays.asList(UserMgmtUtil.unMatchExchangeColumn);
      return this.getProtocolSettings(owaccess, pop, imap, list);
   }

   public ArrayList<String> getProtocolSettings(String owaccess, String pop, String imap, List checkList) {
      ArrayList<String> protocolSettings = new ArrayList<>();
      String encoding = System.getProperty("file.encoding");
      String special = "§";
      if (encoding.equalsIgnoreCase("cp1252")) {
         encoding = "ISO-8859-1";
      }

      if (checkList.contains(1252L)) {
         if (owaccess.equalsIgnoreCase("owaEnable")) {
            protocolSettings.add(
               "HTTP" + special + "1" + special + "1" + special + "" + special + "" + special + "" + special + "" + special + "" + special + ""
            );
         } else {
            protocolSettings.add(
               "HTTP" + special + "0" + special + "1" + special + "" + special + "" + special + "" + special + "" + special + "" + special + ""
            );
         }
      }

      if (checkList.contains(1254L)) {
         if (pop.equalsIgnoreCase("popEnable")) {
            protocolSettings.add(
               "POP3"
                  + special
                  + "1"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + ""
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + ""
                  + special
                  + ""
                  + special
                  + ""
            );
         } else {
            protocolSettings.add(
               "POP3"
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + ""
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + ""
                  + special
                  + ""
                  + special
                  + ""
            );
         }
      }

      if (checkList.contains(1253L)) {
         if (imap.equalsIgnoreCase("imapEnable")) {
            protocolSettings.add(
               "IMAP4"
                  + special
                  + "1"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + ""
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "0"
                  + special
                  + "0"
            );
         } else {
            protocolSettings.add(
               "IMAP4"
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + " "
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "0"
                  + special
                  + "0"
            );
         }
      }

      return protocolSettings;
   }

   public void setMailEnableAttributes(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      String domainName = (String)session.getAttribute("userCreationDomain");
      String meMsgRestriction = (String)this.get("meMsgRestriction");
      ArrayList<Properties> ACCEPT_MESSAGES_FROM = new ArrayList<>();
      ArrayList<Properties> REJECT_MESSAGES_FROM = new ArrayList<>();
      String meMRrecipientsDNString = (String)this.get("meMRrecipientsDNString");
      StringTokenizer stringTokenizer = new StringTokenizer(meMRrecipientsDNString, "||");
      ArrayList meMRrecipientsDNList = new ArrayList();
      ArrayList meMRrecipientsDisplayList = new ArrayList();
      this.out.log(Level.INFO, "Tokens : " + meMRrecipientsDNString);
      this.out.log(Level.INFO, "Tokens COunt : " + stringTokenizer.countTokens());
      if (meMsgRestriction.equalsIgnoreCase("onlyFrom")) {
         while (stringTokenizer.hasMoreTokens()) {
            Properties properties = new Properties();
            String dnString = stringTokenizer.nextToken();
            if (dnString.contains("&amp;")) {
               dnString = dnString.replaceAll("&amp;", "&");
            } else if (dnString.contains("&lt;")) {
               dnString = dnString.replaceAll("&lt;", "<");
            } else if (dnString.contains("&gt;")) {
               dnString = dnString.replaceAll("&gt;", ">");
            }

            properties.setProperty("Distinguished_Name", dnString);
            ACCEPT_MESSAGES_FROM.add(properties);
            meMRrecipientsDNList.add(dnString);
            meMRrecipientsDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, dnString));
         }
      } else if (meMsgRestriction.equalsIgnoreCase("fromExcept")) {
         while (stringTokenizer.hasMoreTokens()) {
            Properties properties = new Properties();
            String dnString = stringTokenizer.nextToken();
            if (dnString.contains("&amp;")) {
               dnString = dnString.replaceAll("&amp;", "&");
            } else if (dnString.contains("&lt;")) {
               dnString = dnString.replaceAll("&lt;", "<");
            } else if (dnString.contains("&gt;")) {
               dnString = dnString.replaceAll("&gt;", ">");
            }

            properties.setProperty("Distinguished_Name", dnString);
            REJECT_MESSAGES_FROM.add(properties);
            meMRrecipientsDNList.add(dnString);
            meMRrecipientsDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, dnString));
         }
      }

      this.set("meMRrecipientsDNList", meMRrecipientsDNList);
      this.set("meMRrecipientsDisplayList", meMRrecipientsDisplayList);
      this.set("REJECT_MESSAGES_FROM", REJECT_MESSAGES_FROM);
      this.set("ACCEPT_MESSAGES_FROM", ACCEPT_MESSAGES_FROM);
      String meDelivSize = (String)this.get("meDelivSize");
      if (meDelivSize.equals("default")) {
         this.set("ME_IN_MESSAGE_SIZE", "");
      }
   }

   public void setCustomAttributes(HttpServletRequest request) throws Exception {
      String[] ldapNamesArray = request.getParameterValues("ldapName");
      String[] ldapValuesArray = request.getParameterValues("ldapValue");
      ArrayList<Properties> customAttribsList = new ArrayList<>();
      if (ldapNamesArray != null) {
         for (int i = 0; i < ldapNamesArray.length; i++) {
            if (!ldapNamesArray[i].equalsIgnoreCase("") && !ldapValuesArray[i].equalsIgnoreCase("")) {
               Properties properties = new Properties();
               properties.setProperty("CUSTOM_ATTRIB_NAME", ldapNamesArray[i]);
               properties.setProperty("CUSTOM_ATTRIB_VALUE", ldapValuesArray[i]);
               customAttribsList.add(properties);
            }
         }
      }

      AddUserClientUtil.setCustomAttributes(this, customAttribsList);
   }

   public void setCheckPrivilege(boolean b) {
      this.privilege = b;
   }

   public void set(String key, Object value) {
      this.set(key, value, this.privilege);
   }

   public void set(String key, Object value, boolean checkPrivilege) {
      if (value != null) {
         boolean authorized = true;

         try {
            if (checkPrivilege && this.ids != null) {
               ArrayList attributeList = AddUserHandler.getInstance().getAttributeList();

               for (int i = 0; i < attributeList.size(); i++) {
                  Hashtable attributeDetails = (Hashtable)attributeList.get(i);
                  if (attributeDetails.get("ATTRIB_COLUMN_NAME").equals(key)) {
                     Long actionId = (Long)attributeDetails.get(this.privilegeId);
                     if (actionId != null) {
                        boolean b = false;

                        for (int j = 0; j < this.ids.length; j++) {
                           if (actionId.equals(this.ids[j])) {
                              b = true;
                           }
                        }

                        if (!b) {
                           authorized = false;
                           this.out.log(Level.FINE, "UnAuthorized User. Trying to set the Property " + key);
                        }
                     }
                  }
               }
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }

         if (authorized) {
            super.set(key, value);
         }
      }
   }

   public Object get(String key) {
      Object obj = super.get(key);
      return obj instanceof String ? HtmlUtil.htmlUnescape((String)obj) : obj;
   }

   public Map getMap() {
      Map<String, Object> map = super.getMap();

      for (String key : map.keySet()) {
         Object val = map.get(key);
         if (val instanceof String) {
            map.put(key, HtmlUtil.htmlUnescape((String)val));
         } else if (val instanceof Hashtable) {
            Hashtable<String, Object> h = (Hashtable<String, Object>)val;

            for (String innerKey : h.keySet()) {
               Object innerVal = h.get(innerKey);
               if (innerVal instanceof String[]) {
                  String[] innerVals = (String[])innerVal;
                  String[] cusVals = new String[innerVals.length];

                  for (int i = 0; i < innerVals.length; i++) {
                     cusVals[i] = HtmlUtil.htmlUnescape(innerVals[i]);
                  }

                  h.put(innerKey, cusVals);
               }
            }

            map.put(key, h);
         }
      }

      return map;
   }
}
