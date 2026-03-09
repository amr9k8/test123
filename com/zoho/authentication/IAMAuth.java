package com.zoho.authentication;

import com.adventnet.iam.IAMProxy;
import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.Role;
import com.adventnet.iam.User;
import java.util.List;
import java.util.Locale;

public class IAMAuth implements AuthInterface {
   @Override
   public Long getAccountID() {
      User user = IAMUtil.getCurrentUser();
      return user != null ? user.getZUID() : -1L;
   }

   @Override
   public String getLoginName() {
      User user = IAMUtil.getCurrentUser();
      return user != null ? user.getLoginName() : null;
   }

   @Override
   public Long getUserID() {
      User user = IAMUtil.getCurrentUser();
      return user != null ? user.getZUID() : -1L;
   }

   @Override
   public boolean isUserExists(String roleName) {
      for (Role role : IAMProxy.getInstance().getServiceAPI().getAllRoles()) {
         if (role.getRoleName().equals(roleName)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public List<Long> getAccountIDs(List<String> roles) throws Exception {
      return null;
   }

   @Override
   public Locale getLocale() {
      User user = IAMUtil.getCurrentUser();
      return user != null ? new Locale(user.getLanguage(), user.getCountry()) : null;
   }

   @Override
   public boolean isUserAuthenticated() {
      User user = IAMUtil.getCurrentUser();
      return user != null;
   }
}
