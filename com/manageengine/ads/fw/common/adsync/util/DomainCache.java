package com.manageengine.ads.fw.common.adsync.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DomainCache {
   private static final Logger LOGGER = Logger.getLogger(DomainCache.class.getName());

   public static Hashtable<String, String> getDefaultNamingContextVsDomainName() throws Exception {
      Hashtable hash = (Hashtable)CacheHandler.get("DefaultNamingContextVsDomainName");
      if (hash == null || hash.isEmpty()) {
         addDomainCache();
         hash = (Hashtable)CacheHandler.get("DefaultNamingContextVsDomainName");
         if (hash == null) {
            throw new Exception("map cannot be null,check for exception while retrieving data from db");
         }

         if (hash.isEmpty() && ADSDomainHandler.getAllDomainDetails().length() > 0) {
            throw new Exception("atleast single domain should be configured to start the sync,check for exception while retrieving data from db");
         }
      }

      return hash;
   }

   public static Hashtable<String, String> getDomainNameVsDomainDNSName() throws Exception {
      Hashtable hash = (Hashtable)CacheHandler.get("DomainNameVsDomainDNS");
      if (hash == null || hash.isEmpty()) {
         addDomainCache();
         hash = (Hashtable)CacheHandler.get("DomainNameVsDomainDNS");
         if (hash == null) {
            throw new Exception("map cannot be null,check for exception while retrieving data from db");
         }

         if (hash.isEmpty() && ADSDomainHandler.getAllDomainDetails().length() > 0) {
            throw new Exception("atleast single domain should be configured to start the sync,check for exception while retrieving data from db");
         }
      }

      return hash;
   }

   private static void addDomainCache() {
      Hashtable<String, String> dncVSdn = new Hashtable<>();
      Hashtable<String, String> domainNameVsDomainDNSName = new Hashtable<>();

      try {
         Table table = Table.getTable(ADSDomainHandler.tableName);
         SelectQueryImpl selectQuery = new SelectQueryImpl(table);
         selectQuery.addSelectColumn(Column.getColumn(ADSDomainHandler.tableName, "DOMAIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn(ADSDomainHandler.tableName, "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn(ADSDomainHandler.tableName, "DEFAULT_NAMING_CONTEXT"));
         selectQuery.addSelectColumn(Column.getColumn(ADSDomainHandler.tableName, "DOMAIN_DNS_NAME"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator iterator = dataObject.getRows(ADSDomainHandler.tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String domainName = (String)row.get("DOMAIN_NAME");
            String defaultNamingContext = (String)row.get("DEFAULT_NAMING_CONTEXT");
            String domainDNSname = (String)row.get("DOMAIN_DNS_NAME");
            dncVSdn.put(defaultNamingContext, domainName);
            domainNameVsDomainDNSName.put(domainName, domainDNSname);
         }

         CacheHandler.put("DefaultNamingContextVsDomainName", dncVSdn);
         CacheHandler.put("DomainNameVsDomainDNS", domainNameVsDomainDNSName);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured while getting domainCache :", (Throwable)var10);
      }
   }
}
