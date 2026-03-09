package com.manageengine.ads.fw.common.adsync.util;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;

public class AttributeChangesUtil {
   private static final Logger LOGGER = Logger.getLogger(AttributeChangesUtil.class.getName());

   public static ArrayList getList(DataObject dataObject, String[] columnList, String tableName) throws Exception {
      if (dataObject == null || columnList == null || tableName == null) {
         throw new Exception("data object , colum list , tablename cannot be null");
      } else if (columnList.length == 0) {
         LOGGER.log(Level.INFO, "object is empty so only empty array will be returned");
         return new ArrayList();
      } else {
         ArrayList list = new ArrayList();

         try {
            Iterator it = dataObject.getRows(tableName);
            if (it == null) {
               LOGGER.log(Level.INFO, "table was not found at dataobject");
               return new ArrayList();
            }

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Properties properties = new Properties();

               for (String s : columnList) {
                  if (row.get(s) != null) {
                     properties.put(s, row.get(s));
                  }
               }

               list.add(properties);
            }
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var11);
         }

         return list;
      }
   }

   public static String getAccountStatus(int val) {
      StringBuilder str = new StringBuilder();
      if ((val & 2) == 2) {
         str.append("Disabled");
      } else {
         str.append("Enabled");
      }

      return str.toString();
   }

   public static String delegationTrust(int val) {
      StringBuilder str = new StringBuilder();
      if ((val & 524288) == 524288) {
         str.append("Yes");
      } else {
         str.append("No");
      }

      return str.toString();
   }

   public static String getContainerDNFromDN(String distinguishedName) {
      StringBuilder containerDN = new StringBuilder();

      try {
         if (distinguishedName == null) {
            return containerDN.toString();
         }

         LdapName name = new LdapName(distinguishedName);
         List rdns = name.getRdns();

         for (int index = 0; index < rdns.size() - 1; index++) {
            Rdn rdn = (Rdn)rdns.get(index);
            if (index == 0) {
               containerDN = new StringBuilder(rdn.toString());
            } else {
               containerDN.insert(0, rdn.toString() + ",");
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var6);
      }

      return containerDN.toString();
   }

   public static String getNameFromDN(String distinguishedName) {
      if (distinguishedName == null) {
         LOGGER.log(Level.SEVERE, "given dn is null");
         throw new NullPointerException();
      } else {
         String returnValue = "";

         try {
            LdapName dn = new LdapName(distinguishedName);
            List rdns = dn.getRdns();
            returnValue = (String)((Rdn)rdns.get(rdns.size() - 1)).getValue();
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var4);
         }

         return returnValue;
      }
   }

   public static long getNoOfDays(Long longObj) {
      if (longObj == null) {
         LOGGER.log(Level.SEVERE, "given time is null");
         throw new NullPointerException();
      } else {
         longObj = getSystemTimeFromFileTimeForPwdLastSet(longObj);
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
   }

   public static Long getSystemTimeFromFileTimeForPwdLastSet(Long fileTime) {
      return TimeUtil.getSystemTime(fileTime);
   }

   public static String getContainerFlowFromDN(String distinguishedName) throws Exception {
      StringBuilder container = new StringBuilder();
      String containerDN = "";
      Hashtable<String, String> defaultNamingContextVsDomainName = DomainCache.getDefaultNamingContextVsDomainName();
      boolean isConfiguredDomain = false;

      try {
         LdapName name = new LdapName(distinguishedName);
         List rdns = name.getRdns();

         for (int index = 0; index < rdns.size() - 1; index++) {
            Rdn rdn = (Rdn)rdns.get(index);
            if (index == 0) {
               container = new StringBuilder((String)rdn.getValue());
               containerDN = rdn.toString();
            } else {
               container.append("/").append((String)rdn.getValue());
               containerDN = rdn + "," + containerDN;
               if (defaultNamingContextVsDomainName.get(containerDN) != null) {
                  isConfiguredDomain = true;
                  container = new StringBuilder(getDomainDNSName(defaultNamingContextVsDomainName.get(containerDN)));
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var9);
      }

      return !isConfiguredDomain ? "" : container.toString();
   }

   public static String getDomainDNSName(String domainName) {
      if (domainName == null) {
         throw new NullPointerException("domain anem is null");
      } else {
         String domainDNSName = null;

         try {
            domainDNSName = DomainCache.getDomainNameVsDomainDNSName().get(domainName);
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var3);
         }

         return domainDNSName;
      }
   }
}
