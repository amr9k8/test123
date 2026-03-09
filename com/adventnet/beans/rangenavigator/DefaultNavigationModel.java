package com.adventnet.beans.rangenavigator;

import com.adventnet.beans.rangenavigator.events.NavigationEvent;
import com.adventnet.beans.rangenavigator.events.NavigationListener;
import java.util.EventListener;
import javax.swing.event.EventListenerList;

public class DefaultNavigationModel implements NavigationModel {
   private long from;
   private long to;
   private long total;
   private long pageLength = 10L;
   private EventListenerList listeners = new EventListenerList();
   // $VF: synthetic field
   static Class class$com$adventnet$beans$rangenavigator$events$NavigationListener;

   public DefaultNavigationModel(long var1) {
      this.total = var1;
      this.init();
   }

   private void init() {
      if (this.total == 0L) {
         this.from = 0L;
         this.to = 0L;
      } else {
         this.from = 1L;
         this.to = this.from + this.pageLength - 1L;
         if (this.to > this.total) {
            this.to = this.total;
         }
      }
   }

   public void addNavigationListener(NavigationListener var1) {
      this.listeners
         .add(
            class$com$adventnet$beans$rangenavigator$events$NavigationListener == null
               ? (class$com$adventnet$beans$rangenavigator$events$NavigationListener = class$("com.adventnet.beans.rangenavigator.events.NavigationListener"))
               : class$com$adventnet$beans$rangenavigator$events$NavigationListener,
            var1
         );
   }

   public long getEndIndex() {
      return this.to;
   }

   public long getPageLength() {
      return this.pageLength;
   }

   public long getStartIndex() {
      return this.from;
   }

   public long getTotalRecordsCount() {
      return this.total;
   }

   public void removeNavigationListener(NavigationListener var1) {
      this.listeners
         .remove(
            class$com$adventnet$beans$rangenavigator$events$NavigationListener == null
               ? (class$com$adventnet$beans$rangenavigator$events$NavigationListener = class$("com.adventnet.beans.rangenavigator.events.NavigationListener"))
               : class$com$adventnet$beans$rangenavigator$events$NavigationListener,
            var1
         );
   }

   public void setPageLength(long var1) {
      if (this.pageLength != var1) {
         if (this.validate(this.from, this.to, this.total, var1)) {
            this.pageLength = var1;
            this.to = this.from + var1 - 1L;
            if (this.to > this.total) {
               this.to = this.total;
            }

            this.adjustValues();
         }

         this.fireNavigationEvent();
      }
   }

   public void showRange(long var1, long var3) {
      if (this.from != var1 || this.to != var3) {
         if (this.validate(var1, var3, this.total, this.pageLength)) {
            this.from = var1;
            this.to = var3;
            if (this.to > this.total) {
               this.to = this.total;
            }

            this.pageLength = this.to - this.from + 1L;
            this.adjustValues();
         }

         this.fireNavigationEvent();
      }
   }

   private void fireNavigationEvent() {
      EventListener[] var1 = this.listeners
         .getListeners(
            class$com$adventnet$beans$rangenavigator$events$NavigationListener == null
               ? (class$com$adventnet$beans$rangenavigator$events$NavigationListener = class$("com.adventnet.beans.rangenavigator.events.NavigationListener"))
               : class$com$adventnet$beans$rangenavigator$events$NavigationListener
         );

      for (int var2 = 0; var2 < var1.length; var2++) {
         NavigationListener var3 = (NavigationListener)var1[var2];
         var3.navigationChanged(new NavigationEvent(this));
      }
   }

   public boolean validate(long var1, long var3, long var5, long var7) {
      if (var1 >= 0L && var3 >= 0L && var7 > 0L && var5 >= 0L) {
         if ((var1 == 0L || var3 == 0L) && var5 != 0L) {
            return false;
         } else {
            return var1 > var3 ? false : var5 >= var1;
         }
      } else {
         return false;
      }
   }

   protected void adjustValues() {
      if (this.getTotalRecordsCount() == 0L) {
         this.from = 0L;
         this.to = 0L;
      } else {
         if (this.from <= 0L && this.getTotalRecordsCount() > 0L) {
            this.from = 1L;
            this.to = this.from + this.pageLength - 1L;
         }

         if (this.to > this.getTotalRecordsCount()) {
            this.to = this.getTotalRecordsCount();
            this.from = this.to - this.pageLength;
            if (this.from < 0L) {
               this.from = this.getTotalRecordsCount() > 0L ? 1L : 0L;
            }
         }

         if (this.to - this.from + 1L < this.pageLength && this.getTotalRecordsCount() - this.pageLength < this.from) {
            this.to = this.getTotalRecordsCount();
         }
      }
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
