package org.tanukisoftware.wrapper.security;

import java.security.Permission;
import java.security.PermissionCollection;
import java.util.Enumeration;
import java.util.Vector;
import org.tanukisoftware.wrapper.WrapperManager;

final class WSCollection extends PermissionCollection {
   private static final long serialVersionUID = 7056999828486119722L;
   private Vector m_permissions = new Vector();

   public WSCollection() {
   }

   public void add(Permission permission) {
      if (!(permission instanceof WrapperServicePermission)) {
         throw new IllegalArgumentException(WrapperManager.getRes().getString("invalid permission: {0}", permission));
      } else if (this.isReadOnly()) {
         throw new SecurityException(WrapperManager.getRes().getString("Collection is read-only."));
      } else {
         this.m_permissions.add(permission);
      }
   }

   public boolean implies(Permission permission) {
      if (!(permission instanceof WrapperServicePermission)) {
         return false;
      } else {
         WrapperServicePermission wsp = (WrapperServicePermission)permission;
         int desiredMask = wsp.getActionMask();
         int pendingMask = desiredMask;
         int foundMask = 0;
         Enumeration en = this.m_permissions.elements();

         while (en.hasMoreElements()) {
            WrapperServicePermission p2 = (WrapperServicePermission)en.nextElement();
            if ((pendingMask & p2.getActionMask()) != 0 && wsp.impliesIgnoreActionMask(p2)) {
               foundMask |= desiredMask & p2.getActionMask();
               if (foundMask == desiredMask) {
                  return true;
               }

               pendingMask = desiredMask ^ foundMask;
            }
         }

         return false;
      }
   }

   public Enumeration elements() {
      return this.m_permissions.elements();
   }
}
