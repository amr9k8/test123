package com.manageengine.idmf.fw.user;

import org.json.JSONObject;

public interface IDMUserInterface {
   JSONObject addUsers(JSONObject var1);

   JSONObject updateUser(JSONObject var1);

   JSONObject deleteUser(Long var1);

   JSONObject getUsers(JSONObject var1);

   IDMUser getUser(Long var1);

   JSONObject getUserDetails(Long var1);

   void setAdditionalAttributes(Long var1, JSONObject var2);

   IDMUser getCurrentUser();

   IDMUser getSuperAdmin();
}
