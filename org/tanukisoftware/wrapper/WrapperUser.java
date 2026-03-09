package org.tanukisoftware.wrapper;

import java.util.ArrayList;
import java.util.List;

public abstract class WrapperUser {
   private String m_user;
   private List m_groups = new ArrayList();

   WrapperUser(String user) {
      this.m_user = user;
   }

   public String getUser() {
      return this.m_user;
   }

   void addGroup(WrapperGroup group) {
      this.m_groups.add(group);
   }

   public WrapperGroup[] getGroups() {
      WrapperGroup[] groups = new WrapperGroup[this.m_groups.size()];
      this.m_groups.toArray(groups);
      return groups;
   }
}
