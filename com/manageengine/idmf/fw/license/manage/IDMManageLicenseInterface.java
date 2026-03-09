package com.manageengine.idmf.fw.license.manage;

import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMManageLicenseInterface {
   JSONObject getDirectoriesLicenseDetails();

   JSONObject getManagedUsers(JSONObject var1);

   JSONObject unassignLicenseToAllUsers(Long var1);

   JSONObject unassignLicenseToUsers(JSONArray var1);

   JSONObject updateDirectoryLicenseConfig(JSONObject var1);
}
