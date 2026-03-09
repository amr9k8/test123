package org.tanukisoftware.wrapper.event;

public interface WrapperEventListener {
   long EVENT_FLAG_SERVICE = 1L;
   long EVENT_FLAG_CONTROL = 2L;
   long EVENT_FLAG_LOGGING = 4L;
   long EVENT_FLAG_REMOTE_CONTROL = 8L;
   long EVENT_FLAG_CORE = -1152921504606846976L;

   void fired(WrapperEvent var1);
}
