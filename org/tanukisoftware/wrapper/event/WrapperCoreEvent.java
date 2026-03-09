package org.tanukisoftware.wrapper.event;

public abstract class WrapperCoreEvent extends WrapperEvent {
   protected WrapperCoreEvent() {
   }

   public long getFlags() {
      return super.getFlags() | -1152921504606846976L;
   }
}
