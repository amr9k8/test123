package com.adventnet.authentication.lm;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.zoho.mickey.bean.BeanHelper;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ADUtil {
   private static ADUtil adUtil = null;
   private Logger logger = Logger.getLogger(ADUtil.class.getName());

   public native String[] getADUsers(String var1, String var2, String var3, String var4) throws Exception;

   public native Properties getADUsersWithEmail(String var1, String var2, String var3, String var4);

   public static ADUtil getInstance() throws Exception {
      if (adUtil == null) {
         adUtil = new ADUtil();
      }

      return adUtil;
   }

   public void agentLog(String str) {
      this.logger.log(Level.INFO, "Log message from Agent : {0}", str);
   }

   public int getAdventNetErrorCode(String hexaCode) throws Exception {
      return 1;
   }

   public static int checkAndAddADUser(String loginName, HttpServletRequest request, String domainName, String roleName) throws Exception {
      loginName = loginName.toLowerCase();
      ArrayList list = new ArrayList();
      list.add("ActiveDirectoryInfo");
      DataObject dataObject = BeanHelper.getCachedPersistenceBean()
         .get("ActiveDirectoryInfo", new Criteria(Column.getColumn("ActiveDirectoryInfo", "DEFAULTDOMAIN"), domainName, 0));
      Row row = dataObject.getFirstRow("ActiveDirectoryInfo");
      String serverName = (String)row.get("SERVERNAME");
      String domain = (String)row.get("DEFAULTDOMAIN");
      String userName = (String)row.get("USERNAME");
      String pword = (String)row.get("PASSWORD");
      pword = AuthUtil.decryptString(pword);
      ADHandler adh = new ADHandler();
      Properties props = adh.getADUserProperty(loginName, domain, serverName, userName, pword, false);
      if (props != null) {
         DataObject accountDO = AuthDBUtil.getAccountDO(loginName, "System", domain);
         if (!accountDO.containsTable("AaaAccount")) {
            WritableDataObject dobj = new WritableDataObject();
            Row userRow = new Row("AaaUser");
            userRow.set(2, loginName);
            dobj.addRow(userRow);
            Row loginRow = new Row("AaaLogin");
            loginRow.set(3, loginName);
            loginRow.set(2, userRow.get(1));
            loginRow.set(4, domainName);
            dobj.addRow(loginRow);
            Row accRow = new Row("AaaAccount");
            accRow.set(3, AuthUtil.getServiceId("System"));
            accRow.set(4, AuthUtil.getAccountProfileId("Profile 1"));
            accRow.set(2, loginRow.get("LOGIN_ID"));
            Row passwordRow = new Row("AaaPassword");
            passwordRow.set(2, loginName);
            passwordRow.set(5, AuthUtil.getPasswordProfileId("Profile 1"));
            dobj.addRow(passwordRow);
            Row accPassRow = new Row("AaaAccPassword");
            accPassRow.set(1, accRow.get(1));
            accPassRow.set(2, passwordRow.get(1));
            dobj.addRow(accPassRow);
            String role = roleName;
            if (roleName == null) {
               role = request.getSession().getServletContext().getInitParameter("DEFAULT_ROLE");
            }

            if (role != null) {
               Row accAuthRow = new Row("AaaAuthorizedRole");
               accAuthRow.set(1, accRow.get(1));
               accAuthRow.set(2, AuthUtil.getRoleId(role));
               dobj.addRow(accAuthRow);
            }

            dobj.addRow(accRow);
            Properties generalProp = (Properties)props.get("General");
            if (generalProp != null) {
               String emailAddress = generalProp.getProperty("emailAddress");
               if (emailAddress != null) {
                  Row contactInfoRow = new Row("AaaContactInfo");
                  contactInfoRow.set(2, emailAddress);
                  dobj.addRow(contactInfoRow);
                  Row userContactInfoRow = new Row("AaaUserContactInfo");
                  userContactInfoRow.set(1, userRow.get(1));
                  userContactInfoRow.set(2, contactInfoRow.get(1));
                  dobj.addRow(userContactInfoRow);
               }
            }

            int noOfSubAccounts = -1;
            Row accOwnerProfileRow = new Row("AaaAccOwnerProfile");
            accOwnerProfileRow.set(1, accRow.get(1));
            accOwnerProfileRow.set(2, new Integer(noOfSubAccounts));
            dobj.addRow(accOwnerProfileRow);

            try {
               AuthUtil.createUserAccount(dobj);
            } catch (Exception var25) {
               var25.printStackTrace();
               return 4;
            }

            accountDO = AuthDBUtil.getAccountDO(loginName, "System", domain);
            return 0;
         } else {
            Row newrow = new Row("AaaUser");
            newrow.set("USER_ID", AuthUtil.getUserId(loginName));
            DataObject dataObj = DataAccess.getForPersonality("AaaUserDetails", newrow);
            return 1;
         }
      } else {
         return 2;
      }
   }

   static {
      System.loadLibrary("ADUtil");
   }
}
