package com.adventnet.authentication;

import com.adventnet.authentication.util.AuthUtil;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

/** @deprecated */
public class DefaultRoleAssociator implements RoleAssociator {
   @Override
   public List getDynamicRoles(HttpServletRequest req) {
      return AuthUtil.getAuthHandler().getDynamicRoles(req);
   }
}
