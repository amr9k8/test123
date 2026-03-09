package com.adventnet.authorization;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.xml.DynamicValueHandler;
import java.util.Properties;
import java.util.StringTokenizer;

public class AuthRoleValueHandler implements DynamicValueHandler {
   public Object getColumnValue(String tableName, String columnName, Properties params, String xmlAttrValue) {
      Object colVal = null;
      if (xmlAttrValue.indexOf("/") != -1) {
         StringTokenizer stoken = new StringTokenizer(xmlAttrValue, "/");
         String loginName = stoken.nextToken();
         String serviceName = stoken.nextToken();
         String domainName = null;
         if (stoken.hasMoreTokens()) {
            domainName = stoken.nextToken();
         }

         try {
            colVal = AuthUtil.getAccountId(loginName, serviceName, domainName);
         } catch (DataAccessException var11) {
            var11.printStackTrace();
         }

         return colVal;
      } else {
         return new Long(xmlAttrValue);
      }
   }

   public String getAttributeValue(String tableName, String columnName, Properties params, Object columnValue) {
      return "XYZ";
   }

   public void set(Object obj) {
   }

   public DataObject get() {
      return null;
   }
}
