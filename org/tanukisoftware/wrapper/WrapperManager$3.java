package org.tanukisoftware.wrapper;

class WrapperManager$3 extends Thread {
   WrapperManager$3(String x0) {
      super(x0);
   }

   public void run() {
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("Control event monitor thread started."));
      }

      try {
         WrapperManager.WrapperTickEventImpl tickEvent = new WrapperManager.WrapperTickEventImpl(null);
         int lastTickOffset = 0;
         boolean first = true;
         boolean stoppingLogged = false;

         while (!WrapperManager.access$500()) {
            int offsetDiff;
            if (!WrapperManager.access$800()) {
               int sysTicks = WrapperManager.access$900();
               WrapperManager.access$1008();
               int tickOffset = sysTicks - WrapperManager.access$1000();
               offsetDiff = tickOffset - lastTickOffset;
               if (first) {
                  first = false;
               } else if (offsetDiff > WrapperManager.access$1100()) {
                  WrapperManager.access$1200()
                     .println(WrapperManager.getRes().getString("The timer fell behind the system clock by {0} ms.", new Integer(offsetDiff * 100)));
               } else if (offsetDiff < -WrapperManager.access$1300()) {
                  WrapperManager.access$1200()
                     .println(WrapperManager.getRes().getString("The system clock fell behind the timer by {0} ms.", new Integer(-1 * offsetDiff * 100)));
               }

               lastTickOffset = tickOffset;
            } else {
               offsetDiff = 0;
            }

            int nowTicks = WrapperManager.access$1400();
            long age = WrapperManager.access$1600(WrapperManager.access$1500(), nowTicks);
            if (WrapperManager.access$1700() > 0L && age > WrapperManager.access$1700()) {
               WrapperManager.access$1200()
                  .println(
                     WrapperManager.getRes()
                        .getString("JVM Process has not received any CPU time for {0} seconds.  Extending timeouts.", new Long(age / 1000L))
                  );
               WrapperManager.access$1802(nowTicks);
            }

            WrapperManager.access$1502(nowTicks);
            if (WrapperManager.access$1900()) {
               WrapperManager.WrapperTickEventImpl.access$2002(tickEvent, nowTicks);
               WrapperManager.WrapperTickEventImpl.access$2102(tickEvent, offsetDiff);
               WrapperManager.access$2200(tickEvent);
            }

            if (WrapperManager.isNativeLibraryOk()) {
               if (!WrapperManager.isShuttingDown()) {
                  int event = 0;

                  do {
                     event = WrapperManager.access$2300();
                     if (event != 0) {
                        WrapperManager.access$2400(event);
                     }
                  } while (event != 0);
               } else if (!stoppingLogged) {
                  stoppingLogged = true;
                  if (WrapperManager.access$200()) {
                     WrapperManager.access$300().println(WrapperManager.getRes().getString("Stopped checking for control events."));
                  }
               }
            }

            try {
               Thread.sleep(100L);
            } catch (InterruptedException var14) {
            }
         }
      } finally {
         if (WrapperManager.access$200()) {
            WrapperManager.access$300().println(WrapperManager.getRes().getString("Control event monitor thread stopped."));
         }
      }
   }
}
