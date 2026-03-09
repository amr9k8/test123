package javax.servlet;

public enum DispatcherType {
   FORWARD,
   INCLUDE,
   REQUEST,
   ASYNC,
   ERROR;

   // $VF: synthetic method
   private static DispatcherType[] $values() {
      return new DispatcherType[]{FORWARD, INCLUDE, REQUEST, ASYNC, ERROR};
   }
}
