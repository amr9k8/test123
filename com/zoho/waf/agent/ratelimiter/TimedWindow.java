package com.zoho.waf.agent.ratelimiter;

import com.zoho.waf.util.HashCodeUtil;

public abstract class TimedWindow extends Window {
   protected final int duration;

   protected TimedWindow(int threshold, int duration) {
      super(threshold);
      this.duration = duration;
   }

   public int getThreshold() {
      return this.threshold;
   }

   public int getDuration() {
      return this.duration;
   }

   @Override
   public boolean equal(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         TimedWindow that = (TimedWindow)o;
         return this.threshold != that.threshold ? false : this.duration == that.duration;
      } else {
         return false;
      }
   }

   @Override
   public int hash() {
      return HashCodeUtil.hash((long)super.hashCode(), (long)this.duration);
   }
}
