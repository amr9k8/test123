package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class NamingFormatHandler {
   private static final Pattern PATTERN = Pattern.compile("%{1}\\w+%{1}");

   public static JSONArray getNamingFormats() {
      JSONArray namingFormats = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("SSPNamingFormats", (Criteria)null);
         Iterator iterator = dataObject.getRows("SSPNamingFormats");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            JSONObject namingFormat = new JSONObject();
            namingFormat.put("FORMAT_ID", row.get("FORMAT_ID"));
            namingFormat.put("FORMAT_NAME", row.get("FORMAT_NAME"));
            namingFormat.put("isDefault", row.get("IS_DEFAULT"));
            namingFormats.put(namingFormat);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return namingFormats;
   }

   public static JSONArray getNamingFormats(Long loginId, String domainName, String loginName) {
      JSONArray namingFormats = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("SSPNamingFormats", (Criteria)null);
         Properties attribDetails = getNamingProperties(loginName, domainName, dataObject);
         Properties attribValues = (Properties)attribDetails.get("attribValues");
         String[] allAttrib = (String[])attribDetails.get("attribList");
         Iterator iterator = dataObject.getRows("SSPNamingFormats");

         try {
            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String name = (String)row.get("FORMAT_VALUE");
               name = replaceNames(allAttrib, attribValues, name);
               if (name != null) {
                  JSONObject namingFormat = new JSONObject();
                  namingFormat.put("FORMAT_ID", row.get("FORMAT_ID"));
                  namingFormat.put("FORMAT_NAME", StrUtil.encodeURIComponent(name));
                  namingFormat.put("isDefault", row.get("IS_DEFAULT"));
                  namingFormats.put(namingFormat);
               }
            }
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return namingFormats;
   }

   public static Object getDefaultNamingFormat(String column) {
      Object defaulNamingDetails = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPNamingFormats", "IS_DEFAULT"), 1, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPNamingFormats", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("SSPNamingFormats");
            defaulNamingDetails = r.get(column);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return defaulNamingDetails;
   }

   public static String getUserDisplayName(HttpServletRequest request) {
      String displayName = null;
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      if (ADMPRoleHandler.isADSSPUser(loginId)) {
         displayName = AuthUtil.getUserCredential().getLoginName();
         session.setAttribute("WELCOME_NAME", displayName);
         return displayName;
      } else {
         String tN = "ADMPUsersPersonal";
         Long[] userIds = new Long[]{loginId, 1L};
         Long formatId = null;
         DataObject o = null;

         try {
            for (Long userId : userIds) {
               Criteria c = new Criteria(Column.getColumn(tN, "LOGIN_ID"), userId, 0);
               o = CommonUtil.getPersistence().get(tN, c);
               if (!o.isEmpty()) {
                  Row r = o.getFirstRow(tN);
                  formatId = (Long)r.get("NAMING_FORMAT_ID");
               }

               if (formatId != null && userId != 1L) {
                  break;
               }
            }

            if (formatId == null) {
               formatId = (Long)getDefaultNamingFormat("FORMAT_ID");
            }

            Criteria cx = new Criteria(Column.getColumn("SSPNamingFormats", "FORMAT_ID"), formatId, 0);
            cx = cx.or(new Criteria(Column.getColumn("SSPNamingFormats", "IS_DEFAULT"), "1", 0));
            Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String loginName = domainDetails.getProperty("LOGIN_NAME");
            o = CommonUtil.getPersistence().get("SSPNamingFormats", cx);
            Properties attribDetails = getNamingProperties(loginName, domainName, o);
            Properties attribValues = (Properties)attribDetails.get("attribValues");
            String[] allAttrib = (String[])attribDetails.get("attribList");
            if (!o.isEmpty()) {
               Row r = o.getRow("SSPNamingFormats", new Criteria(Column.getColumn("SSPNamingFormats", "FORMAT_ID"), formatId, 0));
               if (r != null) {
                  displayName = r.get("FORMAT_VALUE") != null ? (String)r.get("FORMAT_VALUE") : "1";
                  displayName = replaceNames(allAttrib, attribValues, displayName);
                  if (displayName == null) {
                     displayName = (String)getDefaultNamingFormat("FORMAT_VALUE");
                     displayName = replaceNames(allAttrib, attribValues, displayName);
                     if (displayName == null) {
                        displayName = loginName;
                     }
                  }
               } else {
                  displayName = loginName;
               }
            } else {
               displayName = loginName;
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         }

         displayName = IAMEncoder.encodeHTML(displayName);
         session.setAttribute("WELCOME_NAME", displayName);
         return displayName;
      }
   }

   public static Properties getNamingProperties(String loginName, String domainName, DataObject dataObject) {
      StringBuffer allFormatValue = new StringBuffer();
      Properties attributeDetails = new Properties();

      try {
         Iterator ite = dataObject.get("SSPNamingFormats", "FORMAT_VALUE");

         while (ite.hasNext()) {
            allFormatValue.append((String)ite.next());
         }

         Matcher matcher = PATTERN.matcher(allFormatValue);
         Properties attribValues = null;
         ArrayList allAttribList = new ArrayList();

         while (matcher.find()) {
            String attribute = allFormatValue.substring(matcher.start() + 1, matcher.end() - 1);
            allAttribList.add(attribute);
         }

         String[] allAttrib = allAttribList.toArray(new String[allAttribList.size()]);
         attribValues = UserUtil.getUserObjectDetails(loginName, domainName, allAttrib);
         attributeDetails.put("attribValues", attribValues);
         attributeDetails.put("attribList", allAttrib);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return attributeDetails;
   }

   public static String replaceNames(String[] allAttrib, Properties attribValues, String displayName) {
      for (String attrib : allAttrib) {
         Pattern PATTERN = Pattern.compile("%" + attrib + "%");
         Matcher matcher = PATTERN.matcher(displayName);
         String value = (String)attribValues.get(attrib);
         if (value == null && displayName.indexOf(attrib) != -1) {
            displayName = null;
            break;
         }

         displayName = matcher.replaceAll(Matcher.quoteReplacement(attribValues.getProperty(attrib, "")));
      }

      return displayName;
   }
}
