package org.tanukisoftware.wrapper.event;

import java.util.EventObject;
import org.tanukisoftware.wrapper.WrapperManager;

public abstract class WrapperEvent extends EventObject {
   protected WrapperEvent() {
      super(WrapperManager.class);
   }

   public long getFlags() {
      return 0L;
   }
}
