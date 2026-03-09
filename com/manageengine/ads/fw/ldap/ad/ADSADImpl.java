package com.manageengine.ads.fw.ldap.ad;

import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.Properties;

public class ADSADImpl implements ADSADInterface {
   @Override
   public ArrayList getOjectValueList(Properties properties, String uniqueAttribute, String loginName, ArrayList<String> attrList) {
      loginName = StrUtil.ldapEscape(loginName);
      String searchString = "(&(objectClass=user)(objectCategory=person)(" + uniqueAttribute + "=" + loginName + "))";
      ArrayList list = new ArrayList();

      try {
         list = ADSNativeHandler.getObjectsWithOutListener(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return list;
   }

   @Override
   public String getObjectValue(Properties properties, String matchLDAP, String matchValue, String ldapName) {
      String string = null;

      try {
         ArrayList attrList = new ArrayList();
         attrList.add(ldapName);
         String searchString = "(&(objectClass=user)(objectCategory=person)(" + matchLDAP + "=" + matchValue + "))";
         if ("objectGUID".equals(matchLDAP)) {
            matchValue = matchValue.substring(matchValue.indexOf("{") + 1, matchValue.lastIndexOf("}"));
            Properties userDetails = ADSNativeHandler.getObjectFromGUID(properties, matchValue, attrList);
            ArrayList disList = (ArrayList)userDetails.get(ldapName);
            if (disList != null && !disList.isEmpty()) {
               string = (String)disList.get(0);
            }

            return string;
         }

         ArrayList list = new ArrayList();

         try {
            list = ADSNativeHandler.getObjectsWithOutListener(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
         } catch (Exception var11) {
            var11.printStackTrace();
         }

         if (!list.isEmpty()) {
            new Properties();
            Properties userDetails = (Properties)list.get(0);
            ArrayList disList = (ArrayList)userDetails.get(ldapName);
            if (disList != null && !disList.isEmpty()) {
               string = (String)disList.get(0);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return string;
   }
}
