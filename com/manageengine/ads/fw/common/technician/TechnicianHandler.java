package com.manageengine.ads.fw.common.technician;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class TechnicianHandler {
   private LinkedHashMap<String, Long> roleNameVsId = new LinkedHashMap<>();
   private LinkedHashMap<Long, String> roleIdVsName = new LinkedHashMap<>();

   public LinkedHashMap<Long, String> getRoleIdVsName() {
      return this.roleIdVsName;
   }

   public TechnicianHandler() throws Exception {
      this.loadRoleData();
   }

   public String getRoleName(Long roleId) throws Exception {
      return this.roleIdVsName.get(roleId);
   }

   public JSONObject getAllUserData(boolean... includeCurrentUser) throws Exception {
      JSONObject configurations = new JSONObject();
      LinkedHashMap<Long, String> roles = this.getRoleIdVsName();
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
      JSONArray availableRoles = new JSONArray();
      JSONArray allUsersAndRoles = new JSONArray();
      JSONObject idVsTitle = new JSONObject();
      roles = ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).getRolesValues(roles);
      JSONObject availableUsers = ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).getAllUsers(roles, includeCurrentUser);

      for (Long roleId : roles.keySet()) {
         String roleDisplayName = adsResourceBundle.getString(roles.get(roleId));
         availableRoles.put(new JSONObject().put("title", roleDisplayName + " (Role)").put("id", roleId + "#GROUP"));
         allUsersAndRoles.put(new JSONObject().put("type", "role").put("title", roleDisplayName + " (Role)").put("id", roleId + "#GROUP"));
         idVsTitle.put(roleId + "#GROUP", roleDisplayName + " (Role)");
         JSONArray userArray = availableUsers.optJSONArray(roleId.toString() + "#GROUP");
         if (userArray != null) {
            for (int i = 0; i < userArray.length(); i++) {
               JSONObject userObject = userArray.getJSONObject(i);
               JSONObject usersAndRoles = new JSONObject().put("type", "user").put("id", userObject.get("id")).put("role", roleId + "#GROUP");
               if (userObject.has("email")) {
                  usersAndRoles.put("title", userObject.getString("title") + " (" + userObject.getString("email") + ")")
                     .put("email", userObject.getString("email"));
                  idVsTitle.put(String.valueOf(userObject.getString("id")), userObject.getString("title") + " (" + userObject.getString("email") + ")");
               } else {
                  usersAndRoles.put("title", userObject.getString("title"));
                  idVsTitle.put(String.valueOf(userObject.getString("id")), userObject.getString("title"));
               }

               allUsersAndRoles.put(usersAndRoles);
            }
         }

         configurations.put("availableUsers", availableUsers);
         configurations.put("allRoles", availableRoles);
         configurations.put("allUsersAndRoles", allUsersAndRoles);
         configurations.put("idVsTitle", idVsTitle);
      }

      return configurations;
   }

   public JSONArray getUsers(Long roleId, boolean... includeCurrentUser) throws Exception {
      JSONArray formattedUserArray = new JSONArray();
      LinkedHashMap<Long, String> roleMap = new LinkedHashMap<>();
      roleMap.put(roleId, this.getRoleIdVsName().get(roleId));
      JSONArray userList = ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL"))
         .getAllUsers(roleMap, includeCurrentUser)
         .optJSONArray(roleId.toString() + "#GROUP");
      if (userList != null) {
         for (int index = 0; index < userList.length(); index++) {
            JSONObject userObject = userList.getJSONObject(index);
            JSONObject user = new JSONObject();
            user.put("ELEMENT_BACKUP_ID", userObject.getString("id"));
            user.put("ELEMENT_DISPLAY_NAME", userObject.getString("displayName"));
            user.put("ELEMENT_ID", userObject.getString("id"));
            user.put("ELEMENT_NAME", userObject.getString("displayName"));
            user.put("ELEMENT_TYPE", this.getRoleIdVsName().get(roleId));
            user.put("GROUP_ID", roleId + "#GROUP");
            formattedUserArray.put(user);
         }
      }

      return formattedUserArray;
   }

   public JSONObject getContactObject(JSONArray selectedRoles, List<String> selectedUsers, JSONArray contacts, JSONObject availableUsers) throws Exception {
      JSONObject formedContactObject = new JSONObject();
      JSONArray rolesArray = new JSONArray();
      JSONArray contactArray = new JSONArray();
      if (selectedRoles != null) {
         for (int index = 0; index < selectedRoles.length(); index++) {
            JSONObject contact = new JSONObject();
            String role = selectedRoles.getJSONObject(index).getString("SERVER_VALUE");
            role = ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).getServerRoleName(role);
            contact.put("type", "role");
            contact.put("title", I18N.getInstance().getBundle().getString(role) + " (Role)");
            contact.put("id", this.getRoleId(role) + "#GROUP");
            contactArray.put(contact);
            rolesArray.put(this.getRoleId(role) + "#GROUP");
         }
      }

      Long[] availableRoles = this.getRoleIdVsName().keySet().toArray(new Long[0]);

      for (Long role : availableRoles) {
         JSONArray userArray = availableUsers.optJSONArray(role.toString() + "#GROUP");
         if (userArray != null) {
            for (int i = 0; i < userArray.length(); i++) {
               JSONObject userObject = userArray.getJSONObject(i);
               String userId = userObject.getString("id");
               if (selectedUsers.contains(userId)) {
                  JSONObject contact = new JSONObject();
                  contact.put("type", "user");
                  if (userObject.has("email") && !userObject.getString("email").equals("")) {
                     contact.put("title", userObject.getString("title") + " (" + userObject.getString("email") + ")");
                  } else {
                     contact.put("title", userObject.getString("title"));
                  }

                  contact.put("id", userId);
                  contactArray.put(contact);
               }
            }
         }
      }

      if (contacts != null) {
         for (int index = 0; index < contacts.length(); index++) {
            JSONObject contact = new JSONObject();
            contact.put("type", "contact");
            contact.put("title", contacts.getString(index));
            contact.put("id", index);
            contactArray.put(contact);
         }
      }

      formedContactObject.put("inputs", contactArray);
      formedContactObject.put("roles", rolesArray);
      formedContactObject.put("users", selectedUsers);
      formedContactObject.put("contacts", contacts);
      return formedContactObject;
   }

   public JSONArray getContactSuggestion(String searchValue) throws Exception {
      return ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).getContactSuggestion(searchValue);
   }

   public Long getRoleId(String roleName) {
      return this.roleNameVsId.get(roleName);
   }

   private void loadRoleData() throws Exception {
      DataObject rolesDO = CommonUtil.getPersistence().get("ADSRoles", (Criteria)null);
      if (!rolesDO.isEmpty()) {
         Iterator<Row> rolesItr = rolesDO.getRows("ADSRoles");

         while (rolesItr.hasNext()) {
            Row adsRolesRow = rolesItr.next();
            this.roleIdVsName.put((Long)adsRolesRow.get("ROLE_ID"), adsRolesRow.get("ROLE_NAME").toString());
            this.roleNameVsId.put((String)adsRolesRow.get("ROLE_NAME"), (Long)adsRolesRow.get("ROLE_ID"));
         }
      }
   }
}
