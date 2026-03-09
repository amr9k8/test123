package javax.servlet;

public enum SessionTrackingMode {
   COOKIE,
   URL,
   SSL;

   // $VF: synthetic method
   private static SessionTrackingMode[] $values() {
      return new SessionTrackingMode[]{COOKIE, URL, SSL};
   }
}
