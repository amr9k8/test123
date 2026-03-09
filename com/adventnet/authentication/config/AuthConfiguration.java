package com.adventnet.authentication.config;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.AppConfigurationEntry;
import javax.security.auth.login.Configuration;
import javax.security.auth.login.AppConfigurationEntry.LoginModuleControlFlag;

public class AuthConfiguration extends Configuration {
   private static Logger logger = Logger.getLogger(AuthConfiguration.class.getName());
   private List<String> pamConfigTables = null;
   private Map<String, AppConfigurationEntry[]> authRuleNameVsappConfig = new HashMap<>();
   private String service = null;

   public AuthConfiguration(String serviceName) {
      logger.log(Level.FINEST, "initialized");
      this.pamConfigTables = new ArrayList<>(3);
      this.pamConfigTables.add("AaaService");
      this.pamConfigTables.add("AaaPamConf");
      this.pamConfigTables.add("AaaPamModule");
      this.service = serviceName;
   }

   @Override
   public AppConfigurationEntry[] getAppConfigurationEntry(String authRuleName) {
      if (authRuleName.equals("GSSAPIBindRequest")) {
         Map<String, String> hashMap = new HashMap<>();
         hashMap.put("renewTGT", "false");
         hashMap.put("client", "true");
         hashMap.put("useTicketCache", "true");
         hashMap.put("refreshKrb5Config", "true");
         return new AppConfigurationEntry[]{
            new AppConfigurationEntry(
               "com.sun.security.auth.module.Krb5LoginModule", getLoginModuleControlFlag("REQUIRED"), Collections.unmodifiableMap(hashMap)
            )
         };
      } else {
         logger.log(Level.FINEST, "getAppConfigurationEntry invoked for authRuleName : {0}", authRuleName);
         AppConfigurationEntry[] appConfigEntries = this.authRuleNameVsappConfig.get(authRuleName);
         if (appConfigEntries == null || appConfigEntries.length == 0) {
            appConfigEntries = constructAppConfigEntries(authRuleName, this.service);
         }

         return appConfigEntries;
      }
   }

   private static AppConfigurationEntry[] constructAppConfigEntries(String authRuleName, String service) {
      AppConfigurationEntry[] appConfigEntries = null;

      try {
         Properties authNameVsClassName = new Properties();
         Map<Long, String> authIDVsName = new HashMap<>();
         Map<Long, String> authIDVsClassName = new HashMap<>();
         DataObject pamModuleDO = DataAccess.get("AaaPamModule", (Criteria)null);
         logger.log(Level.FINE, "pamModuleDO :: {0}", pamModuleDO);
         Iterator iterator = pamModuleDO.getRows("AaaPamModule", (Criteria)null);

         while (iterator.hasNext()) {
            Row pamModuleRow = (Row)iterator.next();
            Long authId = (Long)pamModuleRow.get(1);
            String authName = (String)pamModuleRow.get(2);
            String authClass = (String)pamModuleRow.get(4);
            authNameVsClassName.setProperty(authName, authClass);
            authIDVsName.put(authId, authName);
            authIDVsClassName.put(authId, authClass);
         }

         logger.log(Level.FINE, "authNameVsClassName :: {0}", authNameVsClassName);
         logger.log(Level.FINE, "authIDVsClassName :: {0}", authIDVsClassName);
         logger.log(Level.FINE, "authIDVsName :: {0}", authIDVsName);
         List<AppConfigurationEntry> list = new ArrayList<>();
         list.add(new AppConfigurationEntry(authNameVsClassName.getProperty(authRuleName), getLoginModuleControlFlag("REQUIRED"), new HashMap<>(1, 0.25F)));
         List<String> tables = new ArrayList<>();
         tables.add("AaaPamConf");
         tables.add("AaaService");
         Criteria cri = new Criteria(Column.getColumn("AaaService", "NAME"), service != null ? service : "System", 0);
         SelectQuery sq = QueryConstructor.get(tables, cri);
         sq.addSortColumn(new SortColumn(Column.getColumn("AaaPamConf", "EXECORDER"), true));
         DataObject pamConfDO = DataAccess.get(sq);
         logger.log(Level.FINE, "pamConfDO :: {0}", pamConfDO);
         iterator = pamConfDO.getRows("AaaPamConf", (Criteria)null);

         while (iterator.hasNext()) {
            Row pamConfRow = (Row)iterator.next();
            Long id = (Long)pamConfRow.get(2);
            list.add(new AppConfigurationEntry(authIDVsClassName.get(id), getLoginModuleControlFlag((String)pamConfRow.get(3)), new HashMap<>(1, 0.25F)));
         }

         appConfigEntries = list.toArray(new AppConfigurationEntry[0]);
      } catch (Exception var15) {
         var15.printStackTrace();
         logger.log(Level.SEVERE, "Exception occurred while creating AppConfigurationEntry from DB.");
      }

      return appConfigEntries;
   }

   @Override
   public void refresh() {
      this.authRuleNameVsappConfig = new HashMap<>();
   }

   private static LoginModuleControlFlag getLoginModuleControlFlag(String flag) {
      LoginModuleControlFlag controlFlag = null;
      if (flag.equalsIgnoreCase("REQUIRED")) {
         controlFlag = LoginModuleControlFlag.REQUIRED;
      } else if (flag.equalsIgnoreCase("REQUISITE")) {
         controlFlag = LoginModuleControlFlag.REQUISITE;
      } else if (flag.equalsIgnoreCase("SUFFICIENT")) {
         controlFlag = LoginModuleControlFlag.SUFFICIENT;
      } else if (flag.equalsIgnoreCase("OPTIONAL")) {
         controlFlag = LoginModuleControlFlag.OPTIONAL;
      } else {
         logger.log(Level.WARNING, "control flag : {0} is invalid, assuming it as OPTIONAL");
         controlFlag = LoginModuleControlFlag.OPTIONAL;
      }

      return controlFlag;
   }
}
