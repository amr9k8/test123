package com.manageengine.adssp.server.api.idmf;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.directory.ad.IDMBaseActiveDirectoryImpl;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONObject;

public class ActiveDirectoryImpl extends IDMBaseActiveDirectoryImpl {
   public void fillSCIMUserProps(JSONObject userProps, String loginName, Long directoryId) {
      try {
         Criteria userCriteria = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), userProps.optLong("USER_ID"), 0);
         Row userRow = DBUtil.getFirstRow("AaaLogin", userCriteria);
         String[] attribs = new String[]{"mail", "givenName", "sn", "displayName", "sAMAccountName"};
         Properties props = UserUtil.getUserObjectDetails(loginName, userRow.get("DOMAINNAME").toString(), attribs);
         String displayName = (String)props.get("displayName");
         String firstName = (String)props.get("givenName");
         String lastName = (String)props.get("sn");
         String samAccountName = (String)props.get("sAMAccountName");
         firstName = StringUtil.isEmpty(firstName) ? (StringUtil.isEmpty(displayName) ? samAccountName : displayName) : firstName;
         lastName = StringUtil.isEmpty(lastName) ? (StringUtil.isEmpty(displayName) ? samAccountName : displayName) : lastName;
         userProps.put("EMAIL", (String)props.get("mail"));
         userProps.put("FIRST_NAME", firstName);
         userProps.put("LAST_NAME", lastName);
         userProps.put("LOGON_NAME", samAccountName);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in fillSCIMUserProps" + var12.getMessage(), (Throwable)var12);
      }
   }
}
