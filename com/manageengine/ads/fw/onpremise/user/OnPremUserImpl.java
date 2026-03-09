package com.manageengine.ads.fw.onpremise.user;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.user.UserAdapter;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class OnPremUserImpl implements UserAdapter {
   private static final Logger LOGGER = Logger.getLogger(OnPremUserImpl.class.getName());

   public Credential getUserCredential() {
      return AuthUtil.getUserCredential();
   }

   public Credential getUserCredential(long userId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("AaaLogin"));
      query.addSelectColumn(Column.getColumn((String)null, "*"));
      query.addJoin(new Join("AaaLogin", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
      query.addJoin(new Join("AaaAuthorizedRole", "AaaRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      Criteria criteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
      query.setCriteria(criteria);
      DataObject accountDO = DataAccess.get(query);
      WritableCredential wcr = AuthDBUtil.constructCredential(accountDO);
      return AuthUtil.transform(wcr);
   }

   @Override
   public Long getUserId() {
      return this.getUserCredential() == null ? null : this.getUserCredential().getUserId();
   }

   @Override
   public Long getLoginId() {
      return this.getUserCredential() == null ? null : this.getUserCredential().getLoginId();
   }

   @Override
   public boolean isCurrentUserAdmin() throws Exception {
      return this.isAdmin(this.getUserId());
   }

   @Override
   public String getUserDisplayName(long userId) throws Exception {
      try {
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
         DataObject dobj = DBHandler.getPersistenceLiteObject().get("AaaLogin", criteria);
         if (!dobj.isEmpty()) {
            Row loginDetails = dobj.getFirstRow("AaaLogin");
            return (String)loginDetails.get("NAME");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return null;
   }

   @Override
   public String getUserMail(long userId) throws Exception {
      try {
         Table table = Table.getTable("AaaContactInfo");
         SelectQueryImpl sql = new SelectQueryImpl(table);
         sql.addSelectColumn(Column.getColumn("AaaUserContactInfo", "*"));
         sql.addSelectColumn(Column.getColumn("AaaContactInfo", "*"));
         String[] cols1 = new String[]{"CONTACTINFO_ID"};
         String[] cols2 = new String[]{"CONTACTINFO_ID"};
         sql.addJoin(new Join(table, Table.getTable("AaaUserContactInfo"), cols1, cols2, 2));
         sql.setCriteria(new Criteria(Column.getColumn("AaaUserContactInfo", "USER_ID"), userId, 0));
         DataObject obtained = DBHandler.getPersistenceLiteObject().get(sql);
         return (String)obtained.getFirstValue("AaaContactInfo", 2);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while fetching User mail", (Throwable)var8);
         return null;
      }
   }

   @Override
   public Locale getLocale(HttpServletRequest request) throws Exception {
      Locale locale = request.getLocale();
      HttpSession session = request.getSession();
      JSONObject settings = (JSONObject)session.getAttribute("AAA_SYSTEM_SETTINGS");
      if (settings != null) {
         locale = settings.has("USER_LOCALE") ? (Locale)settings.get("USER_LOCALE") : request.getLocale();
      }

      return locale;
   }

   @Override
   public boolean isDefaultAdmin() {
      return this.isDefaultAdmin(this.getUserId());
   }

   @Override
   public boolean isDefaultAdmin(Long userId) {
      return PersonalizeHandler.isDefaultAdmin(userId);
   }

   @Override
   public boolean isGuest(Long userId) throws Exception {
      return false;
   }

   @Override
   public boolean isGuest() throws Exception {
      return false;
   }

   @Override
   public boolean isReadOnlyUser() throws Exception {
      return this.isGuest();
   }

   @Override
   public boolean hasFullReadAccess() throws Exception {
      return this.isCurrentUserAdmin();
   }

   @Override
   public boolean isAdmin(Long userId) {
      List roles = null;

      try {
         Credential credential = this.getUserCredential(userId);
         roles = credential != null ? credential.getRoles() : null;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in OnPremUserImpl.isAdmin:  " + var4);
      }

      return roles != null && (roles.contains("Admin") || roles.contains("Administrator"));
   }

   @Override
   public JSONArray getAllUserRoles() throws Exception {
      JSONArray allUsersRoles = new JSONArray();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
      Iterator roleRows = DBHandler.getPersistenceLiteObject().get("ADSRoles", (Criteria)null).getRows("ADSRoles");

      while (roleRows.hasNext()) {
         Row roleRow = (Row)roleRows.next();
         JSONObject roleDetails = new JSONObject();
         roleDetails.put("id", roleRow.get("ROLE_ID"));
         roleDetails.put("name", resourceBundle.getString((String)roleRow.get("ROLE_NAME")));
         allUsersRoles.put(roleDetails);
      }

      return allUsersRoles;
   }

   @Override
   public JSONArray getAllUsersInfo() throws Exception {
      JSONArray allUsersInfo = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaUser"));
      selectQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addJoin(new Join("AaaUser", "AaaUserContactInfo", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addJoin(new Join("AaaUserContactInfo", "AaaContactInfo", new String[]{"CONTACTINFO_ID"}, new String[]{"CONTACTINFO_ID"}, 2));
      selectQuery.addJoin(new Join("AaaUser", "ADSTechnicianDelegatedRoles", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addJoin(new Join("ADSTechnicianDelegatedRoles", "ADSRoles", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("AaaUser", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
      selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
      selectQuery.addSelectColumn(Column.getColumn("AaaUserContactInfo", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("AaaUserContactInfo", "CONTACTINFO_ID"));
      selectQuery.addSelectColumn(Column.getColumn("AaaContactInfo", "CONTACTINFO_ID"));
      selectQuery.addSelectColumn(Column.getColumn("AaaContactInfo", "EMAILID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegatedRoles", "DELEGATED_ROLE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegatedRoles", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegatedRoles", "ROLE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSRoles", "ROLE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSRoles", "ROLE_NAME"));
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
      DataObject dataObject = DBHandler.getPersistenceLiteObject().get(selectQuery);
      Iterator userRows = dataObject.getRows("AaaUser");

      while (userRows.hasNext()) {
         Row userRow = (Row)userRows.next();
         Row userLoginRow = dataObject.getRow("AaaLogin", userRow);
         Row contactRow = dataObject.getRow("AaaContactInfo", dataObject.getRow("AaaUserContactInfo", userRow));
         Row roleRow = dataObject.getRow("ADSTechnicianDelegatedRoles", userRow);
         Row roleDetailsRow = dataObject.getRow("ADSRoles", roleRow);
         String userName = (String)userLoginRow.get("NAME");
         String userMail = (String)contactRow.get("EMAILID");
         String userDisplayName = StringUtil.isNullOrEmpty(userMail) ? userName : userName + " (" + userMail + ")";
         JSONObject userDetails = new JSONObject();
         userDetails.put("userId", userRow.get("USER_ID"));
         userDetails.put("userName", userName);
         userDetails.put("userDisplayName", userDisplayName);
         userDetails.put("userMail", userMail);
         userDetails.put("userRoleId", roleRow.get("ROLE_ID"));
         userDetails.put("userRoleName", resourceBundle.getString((String)roleDetailsRow.get("ROLE_NAME")));
         allUsersInfo.put(userDetails);
      }

      return allUsersInfo;
   }

   @Override
   public HashSet<Long> getAdminUserIDs() throws Exception {
      return null;
   }

   @Override
   public Object getUserDetails(Long userId) throws Exception {
      return null;
   }

   @Override
   public HashMap<Long, String> getUserIdVsFullName() throws Exception {
      return null;
   }

   @Override
   public Locale getLocale(Long userId) throws Exception {
      return userId != null ? I18NUtil.getLocale(I18NUtil.getLocaleId(userId)) : I18NUtil.getLocale((Long)null);
   }

   @Override
   public JSONObject getUserMailVsUserId(Long[] userIds) throws Exception {
      return null;
   }
}
