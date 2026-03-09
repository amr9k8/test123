package com.manageengine.idmf.fw.user;

public enum IDMUserRole {
   SUPER_ADMIN,
   ADMINISTRATOR,
   USER;

   public static IDMUserRole getRole(String roleString) {
      roleString = roleString.toUpperCase();
      return roleString.equalsIgnoreCase("SUPER ADMIN") ? SUPER_ADMIN : valueOf(roleString);
   }

   public static String getString(IDMUserRole userRole) {
      switch (userRole) {
         case SUPER_ADMIN:
            return "Super Admin";
         case ADMINISTRATOR:
            return "Administrator";
         case USER:
            return "User";
         default:
            return null;
      }
   }
}
