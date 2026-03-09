package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.XmlData;

public interface HotSwapHandler {
   void preInvoke();

   void postInvoke();

   void revertPreInvoke(Throwable var1);

   void revertPostInvoke(Throwable var1);

   boolean allowPatchUpgrade(XmlData var1);
}
