package com.manageengine.idmf.fw.directory;

import com.adventnet.persistence.Row;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMDirectory {
   JSONObject addDirectory(JSONObject var1);

   JSONObject updateDirectory(JSONObject var1);

   JSONObject getDirectoryDetails(Long var1);

   void setAdditionalAttributes(Long var1, JSONObject var2, JSONObject var3, JSONArray var4);

   JSONObject deleteDirectory(JSONObject var1);

   void deletePreviousDirectorySyncData(Long var1);

   JSONObject getAllUsers(String var1, JSONObject var2);

   JSONObject updateDirectoryUser(JSONObject var1);

   void handleSyncedUser(Long var1, String var2, String var3, Row var4);

   boolean isDirectoryUser(String var1);

   JSONObject getDirectoryUser(String var1, Long var2);

   JSONObject getDirectoryUser(Long var1);

   void assignLicense(Long var1, Long var2, JSONArray var3);

   JSONObject unassignLicense(Long var1, JSONArray var2);

   JSONObject unassignLicenseToDirectoryUsers(Long var1, JSONArray var2);

   JSONObject assignLicenseToAllUsers(Long var1);

   JSONObject assignLicenseToUsers(Long var1, JSONArray var2);

   JSONObject assignLicenseToCSVUsers(Long var1, JSONArray var2);

   JSONObject unassignLicenseToCSVUsers(Long var1, JSONArray var2);

   void unassignLicenseToDeletedUsers(Long var1);

   JSONObject getUnmanagedUsers(JSONObject var1);

   JSONObject getManagedUnmanagedUsers(JSONObject var1);

   Integer getActiveUsersCount(Long var1);

   void fillSCIMUserProps(JSONObject var1, String var2, Long var3);

   JSONObject getMappedUserDetails(Long var1, String var2, ArrayList var3);
}
