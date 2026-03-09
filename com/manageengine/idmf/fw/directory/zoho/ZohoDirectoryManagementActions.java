package com.manageengine.idmf.fw.directory.zoho;

import com.adventnet.iam.Group;
import com.adventnet.iam.IAMUtil;
import com.zoho.accounts.Accounts;
import com.zoho.accounts.AccountsConfiguration;
import com.zoho.accounts.AccountsUtil;
import com.zoho.accounts.Accounts.AddressURI;
import com.zoho.accounts.Accounts.UserExtendedInfoURI;
import com.zoho.accounts.Accounts.UserURI;
import com.zoho.accounts.Accounts.RESOURCE.ADDRESS;
import com.zoho.accounts.Accounts.RESOURCE.USER;
import com.zoho.accounts.Accounts.RESOURCE.USEREMAIL;
import com.zoho.accounts.Accounts.RESOURCE.USEREXTENDEDINFO;
import com.zoho.accounts.Accounts.RESOURCE.USERLOCATION;
import com.zoho.accounts.AccountsConstants.GroupType;
import com.zoho.accounts.AccountsConstants.UserType;
import com.zoho.accounts.AccountsProto.Account.User;
import com.zoho.accounts.AccountsProto.Account.User.Address;
import com.zoho.accounts.AccountsProto.Account.User.Password;
import com.zoho.accounts.AccountsProto.Account.User.UserEmail;
import com.zoho.accounts.AccountsProto.Account.User.UserExtendedInfo;
import com.zoho.accounts.AccountsProto.Account.User.UserLocation;
import com.zoho.accounts.AccountsProto.Account.User.UserExtendedInfo.Builder;
import com.zoho.protobuf.Message;
import com.zoho.resource.AuthHeader;
import com.zoho.resource.ResourceException;
import com.zoho.resource.URI;
import com.zoho.resource.util.RESTConstants.HTTPHeader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ZohoDirectoryManagementActions {
   private static final Logger LOGGER = Logger.getLogger(ZohoDirectoryManagementActions.class.toString());
   public String zaid = IAMUtil.getCurrentUser().getZaid();
   public String zaaid = IAMUtil.getCurrentAppAccount().getZaaid();

   public static Long getZOID() {
      return Long.valueOf(IAMUtil.getCurrentUser().getZoid());
   }

   public JSONObject createSingleZohoUser(String firstName, String emailId, String password, HashMap<String, Object> userData) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 1);
      output.put("SEVERITY", 0);

      try {
         if (ZohoDirectoryConstants.USER_API.getUser(emailId) == null) {
            UserExtendedInfo userExtendedInfo = UserExtendedInfo.newBuilder()
               .setEmployeeId((String)userData.getOrDefault("EMPLOYEE_ID", null))
               .setManagerZuid((String)userData.getOrDefault("MANAGER_ZUID", null))
               .build();
            Address userAddress = Address.newBuilder()
               .setAddressType(2)
               .setStreetAddress((String)userData.getOrDefault("STREET", null))
               .setPostBox((String)userData.getOrDefault("PO_BOX", null))
               .setCity((String)userData.getOrDefault("CITY", null))
               .setState((String)userData.getOrDefault("STATE_PROVINCE", null))
               .setPostalCode((String)userData.getOrDefault("ZIP_POSTAL", null))
               .setPhone((String)userData.getOrDefault("HOME_PHONE", null))
               .setCountry((String)userData.getOrDefault("COUNTRY", null))
               .setMobile((String)userData.getOrDefault("MOBILE", null))
               .build();
            UserLocation userLocation = UserLocation.newBuilder().setLocationNameApl((String)userData.getOrDefault("OFFICE", null)).build();
            Address userWorkAddress = Address.newBuilder()
               .setAddressType(1)
               .setCompanyName((String)userData.getOrDefault("COMPANY", null))
               .setJobTitle((String)userData.getOrDefault("TITLE", null))
               .setSeatingLocation((String)userData.getOrDefault("SEATING_LOCATION", null))
               .setFax((String)userData.getOrDefault("FAX", null))
               .setPhone((String)userData.getOrDefault("TELEPHONE_NUMBER", null))
               .build();
            UserEmail userEmail = UserEmail.newBuilder().setEmailId(emailId).setIsPrimary(true).build();
            Password userPassword = Password.newBuilder().setPassword(password).build();
            User zohoUser = User.newBuilder()
               .setFirstName(firstName)
               .setLastName((String)userData.getOrDefault("LAST_NAME", null))
               .setDisplayName((String)userData.getOrDefault("DISPLAY_NAME", null))
               .setUserRole((Integer)userData.getOrDefault("USERROLE", 0))
               .setDateOfJoining((Long)userData.getOrDefault("DATEOFBIRTH", 0L))
               .setDateOfJoining((Long)userData.getOrDefault("DATEOFJOINING", 0L))
               .setAboutMe((String)userData.getOrDefault("DESCRIPTION", null))
               .setGender((String)userData.getOrDefault("GENDER", null))
               .setLanguageCode((String)userData.getOrDefault("LANGUAGE", null))
               .setPassword(userPassword)
               .addUserEmail(userEmail)
               .addAddress(userWorkAddress)
               .addAddress(userAddress)
               .setUserExtendedInfo(userExtendedInfo)
               .setUserLocation(userLocation)
               .setUserStatus(1)
               .setUserType(UserType.USER.name())
               .build();
            boolean notifyUser = (Boolean)userData.getOrDefault("NOTIFYUSER", false);
            List<User> usersToCreate = new ArrayList<>(1);
            usersToCreate.add(zohoUser);
            String zoid = IAMUtil.getCurrentUser().getZoid();
            List<User> user = ZohoDirectoryConstants.USER_API.createOrgUsers(zoid, usersToCreate, notifyUser);
            if (user == null) {
               output.put("RESULT", "Account Created Successfully");
               LOGGER.log(Level.SEVERE, "Account Creation successful");
            } else {
               output.put("RESULT", "Failed to Create New Account");
               output.put("SEVERITY", 2);
            }
         } else {
            output.put("RESULT", "Account Already Exists...Enter a different Email ID");
            output.put("SEVERITY", 2);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
         output.put("SEVERITY", 2);
         output.put("ERROR_MSG", var17.getMessage());
         output.put("RESULT", "Failed to Create New Account");
         LOGGER.log(Level.SEVERE, "Error occurred while adding an user in zoho directory", (Throwable)var17);
      }

      return output;
   }

   public JSONObject updateSingleUser(Long zuid, HashMap<String, Object> userData) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 2);
      output.put("SEVERITY", 0);
      output.put("RESULT", JSONObject.NULL);
      JSONArray errorMessage = new JSONArray();
      JSONArray successMessage = new JSONArray();

      try {
         if (ZohoDirectoryConstants.USER_API.getUserFromZUID(zuid.toString()) != null) {
            String firstName = null;
            String lastName = null;
            String displayName = null;
            String language = null;
            long dateOfBirth = -1L;
            int gender = -1;
            int userProfileAttribute = 0;
            int userAddressAttribute = 0;
            int userExtendedInfoAttribute = 0;
            com.adventnet.iam.Address userAddress = new com.adventnet.iam.Address();
            com.adventnet.iam.Address workAddress = new com.adventnet.iam.Address();
            Builder userExtnInfoBuilder = UserExtendedInfo.newBuilder();

            for (Entry<String, Object> userDataEntry : userData.entrySet()) {
               String var21 = userDataEntry.getKey();
               switch (var21) {
                  case "EMPLOYEE_ID":
                     userExtnInfoBuilder.setEmployeeId((String)userDataEntry.getValue());
                     userExtendedInfoAttribute++;
                     break;
                  case "MANAGER_ZUID":
                     if (zuid.equals(Long.valueOf((String)userDataEntry.getValue()))) {
                        output.put("SEVERITY", 1);
                        errorMessage.put("Cannot update manager. Manager cannot be same as user");
                     } else {
                        userExtnInfoBuilder.setManagerZuid((String)userDataEntry.getValue());
                        userExtendedInfoAttribute++;
                     }
                     break;
                  case "STREET":
                     userAddress.setStreetAddr((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "PO_BOX":
                     userAddress.setPoBox((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "CITY":
                     userAddress.setCity((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "STATE_PROVINCE":
                     userAddress.setState((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "ZIP_POSTAL":
                     userAddress.setPostalCode((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "HOME_PHONE":
                     userAddress.setPhone((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "COUNTRY":
                     userAddress.setCountry((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "MOBILE":
                     userAddress.setMobile((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "COMPANY":
                     workAddress.setCompanyName((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "TITLE":
                     workAddress.setJobTitle((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "SEATING_LOCATION":
                     String seatingLocation = (String)userDataEntry.getValue();
                     AddressURI addressURI = Accounts.getAddressURI(this.zaid, zuid, 1);
                     POSTonPUT(addressURI, Address.newBuilder().setSeatingLocation(seatingLocation).build());
                     break;
                  case "OFFICE":
                     com.zoho.accounts.AccountsProto.Account.User.UserLocation.Builder userLocationBuilder = UserLocation.newBuilder();
                     ZohoDirectoryConstants.USER_API
                        .upsertUserLocation(
                           this.zaid, userLocationBuilder.setLocationNameApl((String)userDataEntry.getValue()).setZuid(zuid.toString()).build()
                        );
                     break;
                  case "FAX":
                     workAddress.setFax((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "TELEPHONE_NUMBER":
                     workAddress.setPhone((String)userDataEntry.getValue());
                     userAddressAttribute++;
                     break;
                  case "EMAIL_ID":
                     String EmailId = (String)userDataEntry.getValue();
                     ZohoDirectoryConstants.USER_API.changePrimaryEmail(zuid, EmailId);
                     break;
                  case "FIRST_NAME":
                     firstName = (String)userDataEntry.getValue();
                     userProfileAttribute++;
                     break;
                  case "LAST_NAME":
                     lastName = (String)userDataEntry.getValue();
                     userProfileAttribute++;
                     break;
                  case "PASSWORD":
                     String Password = (String)userDataEntry.getValue();
                     ZohoDirectoryConstants.USER_API.resetPassword(zuid, Password);
                     break;
                  case "DISPLAY_NAME":
                     displayName = (String)userDataEntry.getValue();
                     userProfileAttribute++;
                     break;
                  case "DESCRIPTION":
                     com.zoho.accounts.AccountsProto.Account.User.Builder userDescBuilder = User.newBuilder();
                     POSTonPUT(Accounts.getUserURI(this.zaid, zuid), userDescBuilder.setAboutMe((String)userDataEntry.getValue()).build());
                     break;
                  case "DATEOFBIRTH":
                     dateOfBirth = (Long)userDataEntry.getValue();
                     userProfileAttribute++;
                     break;
                  case "GENDER":
                     String genderStr = (String)userDataEntry.getValue();
                     gender = genderStr.equals("M") ? 1 : (genderStr.equals("F") ? 0 : 2);
                     userProfileAttribute++;
                     break;
                  case "LANGUAGE":
                     language = (String)userDataEntry.getValue();
                     userProfileAttribute++;
               }
            }

            if (userProfileAttribute > 0) {
               if (ZohoDirectoryConstants.USER_API
                     .changeProfile(zuid.toString(), firstName, lastName, displayName, gender, null, language, null, dateOfBirth, null)
                  != 1) {
                  output.put("SEVERITY", 1);
                  errorMessage.put("Unable to update the user profile");
               } else {
                  successMessage.put("User Profile updated successfully");
               }
            }

            if (userAddressAttribute > 0) {
               if (!ZohoDirectoryConstants.USER_API.changeAddress(zuid, userAddress, workAddress)) {
                  output.put("SEVERITY", 1);
                  errorMessage.put("Unable to update the user address");
               } else {
                  successMessage.put("User Address updated successfully");
               }
            }

            if (userExtendedInfoAttribute > 0) {
               if (!ZohoDirectoryConstants.USER_API.updateUserExtendedInfo(zuid.toString(), userExtnInfoBuilder.build())) {
                  output.put("SEVERITY", 1);
                  errorMessage.put("Unable to update the User Extended Info");
               } else {
                  successMessage.put("User Extended Info updated successfully");
               }
            }

            if (errorMessage.length() == 0) {
               output.put("RESULT", "User Details Updated Successfully");
            } else if (errorMessage.length() >= 3) {
               output.put("SEVERITY", 2);
               output.put("RESULT", "Failed to Update User Details");
               output.put("ERROR_MSG", errorMessage);
            } else {
               output.put("RESULT", "Some of the details failed to update:" + errorMessage + "and" + successMessage);
               output.put("ERROR_MSG", errorMessage);
            }
         }
      } catch (Exception var30) {
         output.put("SEVERITY", 2);
         output.put("ERROR_MSG", var30.getMessage());
         output.put("RESULT", "Failed to Update the User");
         LOGGER.log(Level.SEVERE, "Error occurred while updating an user in zoho directory", (Throwable)var30);
      }

      return output;
   }

   public JSONObject unlockSingleUser(Long zuid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 3);
      output.put("SEVERITY", 0);

      try {
         UserExtendedInfoURI userExtendedInfoURI = Accounts.getUserExtendedInfoURI(this.zaid, zuid);
         if (POSTonPUT(userExtendedInfoURI, UserExtendedInfo.newBuilder().setLockedUntil(-1L).build()) != null) {
            output.put("RESULT", "UNLOCK USER OPERATION SUCCESSFUL");
         } else {
            output.put("RESULT", "UNLOCK USER FAILED");
         }
      } catch (Exception var4) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "UNLOCK USER FAILED");
         output.put("ERROR_MSG", var4.getMessage());
         LOGGER.log(Level.SEVERE, "Error while performing unlock user operation", (Throwable)var4);
      }

      return output;
   }

   public JSONObject resetPasswordSingleUser(Long zuid, String newPassword) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 4);
      output.put("SEVERITY", 0);

      try {
         ZohoDirectoryConstants.USER_API.resetPassword(zuid, newPassword);
         output.put("RESULT", "RESET PASSWORD SUCCESSFUL");
      } catch (Exception var5) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "RESET PASSWORD FAILED");
         output.put("ERROR_MSG", var5.getMessage());
         LOGGER.log(Level.SEVERE, "Error while performing resetPasswordSingleUser operation", (Throwable)var5);
      }

      return output;
   }

   public JSONObject deleteSingleUser(Long zuid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 5);
      output.put("SEVERITY", 0);

      try {
         ZohoDirectoryConstants.USER_API.deleteUser(zuid);
         output.put("RESULT", "DELETE USER SUCCESSFUL");
      } catch (Exception var4) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "DELETE USER FAILED");
         output.put("ERROR_MSG", var4.getMessage());
         LOGGER.log(Level.SEVERE, "Error while performing deleteSingleUser operation", (Throwable)var4);
      }

      return output;
   }

   public JSONObject enableSingleUser(Long zuid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 6);
      output.put("SEVERITY", 0);

      try {
         UserURI userURI = Accounts.getUserURI(this.zaid, zuid);
         if (POSTonPUT(userURI, User.newBuilder().setUserStatus(1).build()) != null) {
            output.put("RESULT", "USER STATUS SET SUCCESSFULLY");
         } else {
            output.put("RESULT", "CHANGE USER STATUS FAILED");
         }
      } catch (Exception var4) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "CHANGE USER STATUS FAILED");
         output.put("ERROR_MSG", var4.getMessage());
         LOGGER.log(Level.SEVERE, "Error while performing enableSingleUser operation", (Throwable)var4);
      }

      return output;
   }

   public JSONObject disableSingleUser(Long zuid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 7);
      output.put("SEVERITY", 0);

      try {
         UserURI userURI = Accounts.getUserURI(this.zaid, zuid);
         if (POSTonPUT(userURI, User.newBuilder().setUserStatus(0).build()) != null) {
            output.put("RESULT", "USER STATUS SET SUCCESSFULLY");
         } else {
            output.put("RESULT", "CHANGE USER STATUS FAILED");
         }
      } catch (Exception var4) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "CHANGE USER STATUS FAILED");
         output.put("ERROR_MSG", var4.getMessage());
         LOGGER.log(Level.SEVERE, "Error while performing disableSingleUser operation", (Throwable)var4);
      }

      return output;
   }

   public JSONObject addSingleUserToGroup(Long zuid, Long zgid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 8);
      output.put("SEVERITY", 0);

      try {
         ZohoDirectoryConstants.GROUP_API.addMemberInGroup(zgid, zuid, false, false, true);
         output.put("RESULT", "USER ADDED TO GROUP SUCCESSFULLY");
      } catch (Exception var5) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "ADDING MEMBER TO GROUP FAILED");
         output.put("ERROR_MSG", var5.getMessage());
         LOGGER.log(Level.SEVERE, "Error while performing addSingleUserToGroup operation", (Throwable)var5);
      }

      return output;
   }

   public JSONObject resetPasswordBulkUsers(Long[] zuids, String newPassword) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 9);
      JSONArray results = new JSONArray();

      for (Long zuid : zuids) {
         JSONObject resultRow = new JSONObject();
         resultRow.put(String.valueOf(zuid), this.resetPasswordSingleUser(zuid, newPassword));
         results.put(resultRow);
      }

      output.put("RESULT", results);
      return output;
   }

   public JSONObject enableBulkUsers(Long[] zuids) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 10);
      JSONArray results = new JSONArray();

      for (Long zuid : zuids) {
         JSONObject resultRow = new JSONObject();
         resultRow.put(String.valueOf(zuid), this.enableSingleUser(zuid));
         results.put(resultRow);
      }

      output.put("RESULT", results);
      return output;
   }

   public JSONObject disableBulkUsers(Long[] zuids) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 11);
      JSONArray results = new JSONArray();

      for (Long zuid : zuids) {
         JSONObject resultRow = new JSONObject();
         resultRow.put(String.valueOf(zuid), this.disableSingleUser(zuid));
         results.put(resultRow);
      }

      output.put("RESULT", results);
      return output;
   }

   public JSONObject deleteBulkUsers(Long[] zuids) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 12);
      JSONArray results = new JSONArray();

      for (Long zuid : zuids) {
         JSONObject resultRow = new JSONObject();
         resultRow.put(String.valueOf(zuid), this.deleteSingleUser(zuid));
         results.put(resultRow);
      }

      output.put("RESULT", results);
      return output;
   }

   public JSONObject unlockBulkUsers(Long[] zuids) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 13);
      JSONArray results = new JSONArray();

      for (Long zuid : zuids) {
         JSONObject resultRow = new JSONObject();
         resultRow.put(String.valueOf(zuid), this.unlockSingleUser(zuid));
         results.put(resultRow);
      }

      output.put("RESULT", results);
      return output;
   }

   public JSONObject addBulkUsersToGroup(Long[] zuids, Long zgid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 14);
      output.put("SEVERITY", 0);

      try {
         if (ZohoDirectoryConstants.GROUP_API.addMembersInGroup(Long.parseLong(this.zaaid), zgid, zuids, 0)) {
            output.put("RESULT", "USERS ADDED SUCCESSFULLY TO GROUP");
         } else {
            output.put("SEVERITY", 2);
            output.put("RESULT", "ADDING USERS TO GROUP FAILED");
         }
      } catch (Exception var5) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "ADDING USERS TO GROUP FAILED");
         LOGGER.log(Level.SEVERE, "Error while performing addBulkUsersToGroup operation", (Throwable)var5);
      }

      return output;
   }

   public JSONObject removeSingleUserFromGroup(Long zuid, Long zgid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 15);
      output.put("SEVERITY", 0);

      try {
         if (ZohoDirectoryConstants.GROUP_API.deleteMemberFromGroup(zuid, zgid)) {
            output.put("RESULT", "USER REMOVED SUCCESSFULLY FROM GROUP");
         } else {
            output.put("SEVERITY", 2);
            output.put("RESULT", "FAILED TO REMOVE USER FROM GROUP");
         }
      } catch (Exception var5) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "FAILED TO REMOVE USER FROM GROUP");
         LOGGER.log(Level.SEVERE, "Error while performing removeSingleUserFromGroup operation", (Throwable)var5);
      }

      return output;
   }

   public JSONObject removeBulkUsersFromGroup(Long[] zuids, Long zgid) {
      JSONObject output = new JSONObject();
      output.put("OPERATION_ID", 16);
      output.put("SEVERITY", 0);

      try {
         if (ZohoDirectoryConstants.GROUP_API.deleteMembersFromGroup(zgid, zuids)) {
            output.put("RESULT", "USER REMOVED SUCCESSFULLY FROM GROUP");
         } else {
            output.put("SEVERITY", 2);
            output.put("RESULT", "FAILED TO REMOVE USER FROM GROUP");
         }
      } catch (Exception var5) {
         output.put("SEVERITY", 2);
         output.put("RESULT", "FAILED TO REMOVE USER FROM GROUP");
         LOGGER.log(Level.SEVERE, "Error while performing removeBulkUsersFromGroup operation", (Throwable)var5);
      }

      return output;
   }

   public static boolean addOrgLocation() {
      boolean result = true;
      long zoid = getZOID();

      try {
         if (ZohoDirectoryConstants.ORG_API.getAllOrgLocation(zoid) == null) {
            com.adventnet.iam.Address tuticorin = new com.adventnet.iam.Address("Tuticorin");
            com.adventnet.iam.Address coimbatore = new com.adventnet.iam.Address("Coimbatore");
            com.adventnet.iam.Address madurai = new com.adventnet.iam.Address("Madurai");
            com.adventnet.iam.Address chennai = new com.adventnet.iam.Address("Chennai");
            ZohoDirectoryConstants.ORG_API.addOrgLocation(zoid, "Tuticorin", tuticorin);
            ZohoDirectoryConstants.ORG_API.addOrgLocation(zoid, "Coimbatore", coimbatore);
            ZohoDirectoryConstants.ORG_API.addOrgLocation(zoid, "Madurai", madurai);
            ZohoDirectoryConstants.ORG_API.addOrgLocation(zoid, "Chennai", chennai);
         }
      } catch (Exception var7) {
         result = false;
         LOGGER.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return result;
   }

   public long createSingleGroup(String groupName) {
      long zgid = -1L;

      try {
         zgid = ZohoDirectoryConstants.GROUP_API.addGroup(getZOID(), groupName, null, Long.parseLong(IAMUtil.getCurrentUser().getZuid()), null, null);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while performing createSingleGroup operation", (Throwable)var5);
      }

      return zgid;
   }

   public ArrayList<Group> getOrgGroupList() {
      ArrayList<Group> orgGroupList = null;

      try {
         if (ZohoDirectoryConstants.GROUP_API.getOrgGroupsCount(getZOID()) != 0L) {
            orgGroupList = (ArrayList<Group>)ZohoDirectoryConstants.GROUP_API.getOrgGroups(getZOID(), GroupType.IAM.getType(), 1, 1000);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while performing getOrgGroupList operation", (Throwable)var3);
      }

      return orgGroupList;
   }

   public ArrayList<com.adventnet.iam.User> getOrgActiveUserList() {
      ArrayList<com.adventnet.iam.User> orgUserList = null;

      try {
         if (ZohoDirectoryConstants.ORG_API.getOrgUsersCount(getZOID()) != 0L) {
            orgUserList = (ArrayList<com.adventnet.iam.User>)ZohoDirectoryConstants.ORG_API.getOrgUsers(getZOID(), 1, 1, 1000);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
         LOGGER.log(Level.SEVERE, "Error while performing getOrgActiveUserList operation", (Throwable)var3);
      }

      return orgUserList;
   }

   public static User getOrgUser(Long zuid) {
      User user = null;
      Long zaid = Long.valueOf(IAMUtil.getCurrentUser().getZaid());
      UserURI userURI = (UserURI)Accounts.getUserURI(zaid, zuid)
         .addSubResource(USER.table())
         .addSubResource(USEREMAIL.table())
         .addSubResource(USEREXTENDEDINFO.table())
         .addSubResource(USERLOCATION.table())
         .addSubResource(ADDRESS.table());
      return (User)GET(userURI);
   }

   public static Message GET(URI uri) {
      Message[] m = GETS(uri);
      return m != null && m.length > 0 ? m[0] : null;
   }

   public static Message[] GETS(URI uri) {
      try {
         return setAuthHeader(uri).GETS();
      } catch (ResourceException var2) {
         LOGGER.log(Level.FINE, null, var2);
         return null;
      }
   }

   public static URI setAuthHeader(URI uri) {
      if (uri != null) {
         if (!"true".equalsIgnoreCase((String)uri.getAttribute("send.mail"))) {
            uri.addHeader(HTTPHeader.DISABLE_MAIL.getName(), "true");
         }

         if ((uri.getAuthHeader() == null || "".equals(uri.getAuthHeader().toString())) && IAMUtil.getCurrentTicket() != null) {
            AuthHeader ah = AuthHeader.getInstance(IAMUtil.getCurrentTicket(), (String)AccountsConfiguration.COOKIE_DOMAIN.getValue());
            if (IAMUtil.getCurrentUser() != null) {
               ah.setZaid(IAMUtil.getCurrentUser().getZaid());
               ah.setZuid(Long.parseLong(IAMUtil.getCurrentUser().getZuid()) + "");
            }

            return uri.setAuthHeader(ah);
         }

         if (AccountsUtil.getCurrentAuthHeader() != null && !"".equals(AccountsUtil.getCurrentAuthHeader().toString())) {
            return uri.setAuthHeader(AccountsUtil.getCurrentAuthHeader());
         }
      }

      return uri;
   }

   public static URI POSTonPUT(URI uri, Message m) {
      try {
         return setAuthHeader(uri).POSTONPUT(m);
      } catch (ResourceException var3) {
         LOGGER.log(Level.FINE, null, var3);
         return null;
      }
   }
}
