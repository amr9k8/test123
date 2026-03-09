package org.tanukisoftware.wrapper.security;

import java.security.AccessControlException;
import java.security.BasicPermission;
import java.security.Permission;
import java.util.ArrayList;
import java.util.StringTokenizer;
import org.tanukisoftware.wrapper.WrapperManager;

public final class WrapperUserEventPermission extends BasicPermission {
   private static final long serialVersionUID = 8916489326587298168L;
   private final int EVENT_MIN = 1;
   private final int EVENT_MAX = 32767;
   private ArrayList m_eventArr;

   public WrapperUserEventPermission(String action) {
      super("fireUserEvent", String.valueOf(action));
      this.parseValids(action);
   }

   public WrapperUserEventPermission(String name, String action) {
      super(name, action);
      this.parseValids(action);
   }

   public String getActions() {
      String s = "";

      for (int i = 0; i < this.m_eventArr.size(); i++) {
         if (i > 0) {
            s = s.concat(",");
         }

         s = s.concat((String)this.m_eventArr.get(i));
      }

      return s;
   }

   public boolean implies(Permission p2) {
      int check = Integer.parseInt(p2.getActions());

      for (int i = 0; i < this.m_eventArr.size(); i++) {
         String element = (String)this.m_eventArr.get(i);
         int border = element.indexOf(45);
         if (border >= 0) {
            int min = Integer.parseInt(element.substring(0, border));
            int max = Integer.parseInt(element.substring(border + 1));
            if (min <= check && check <= max) {
               return true;
            }
         } else {
            int current = Integer.parseInt(element);
            if (current == check) {
               return true;
            }
         }
      }

      return false;
   }

   private void parseValids(String action) {
      int lastValue = 0;
      this.m_eventArr = new ArrayList();
      if (action.compareTo("*") == 0) {
         this.m_eventArr.add(new String("1-32767"));
      } else {
         StringTokenizer strok = new StringTokenizer(action.trim(), ",");

         while (strok.hasMoreTokens()) {
            String element = strok.nextToken();
            if (element.indexOf(42) >= 0) {
               throw new AccessControlException(WrapperManager.getRes().getString("can''t define ''*'' inside a sequence."));
            }

            int range = element.indexOf("-");
            if (range < 0) {
               int currentValue = Integer.parseInt(element);
               if (currentValue < lastValue) {
                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is not sorted.", new Integer(currentValue)));
               }

               lastValue = currentValue;
               this.m_eventArr.add(element);
            } else if (range == 0) {
               if (this.m_eventArr.size() != 0) {
                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} has to be first element in sequence.", element));
               }

               lastValue = Integer.parseInt(element.substring(1));
               if (lastValue <= 1 || lastValue > 32767) {
                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is out of bounds.", new Integer(lastValue)));
               }

               this.m_eventArr.add(new String("1-" + lastValue));
            } else if (range == element.length() - 1) {
               int currentValue = Integer.parseInt(element.substring(0, element.length() - 1));
               if (currentValue <= 1 || currentValue > 32767) {
                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is out of bounds.", new Integer(lastValue)));
               }

               if (currentValue < lastValue) {
                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is not sorted.", new Integer(currentValue)));
               }

               lastValue = currentValue;
               if (strok.hasMoreTokens()) {
                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} has to be last element in sequence.", element));
               }

               this.m_eventArr.add(currentValue + "-" + 32767);
            } else {
               int currentValuex = Integer.parseInt(element.substring(0, range));
               if (currentValuex > 1 && currentValuex <= 32767) {
                  if (currentValuex < lastValue) {
                     throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is not sorted.", new Integer(currentValuex)));
                  }

                  currentValuex = Integer.parseInt(element.substring(range + 1));
                  if (currentValuex > 1 && currentValuex <= 32767) {
                     if (currentValuex < currentValuex) {
                        throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is not sorted.", new Integer(currentValuex)));
                     }

                     this.m_eventArr.add(currentValuex + "-" + currentValuex);
                     lastValue = currentValuex;
                     continue;
                  }

                  throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is out of bounds.", new Integer(currentValuex)));
               }

               throw new AccessControlException(WrapperManager.getRes().getString("Value {0} is out of bounds.", new Integer(lastValue)));
            }
         }
      }
   }
}
