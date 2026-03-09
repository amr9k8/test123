package javax.servlet.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Inherited
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ServletSecurity {
   HttpConstraint value() default @HttpConstraint;

   HttpMethodConstraint[] httpMethodConstraints() default {};

   public static enum EmptyRoleSemantic {
      PERMIT,
      DENY;

      // $VF: synthetic method
      private static ServletSecurity.EmptyRoleSemantic[] $values() {
         return new ServletSecurity.EmptyRoleSemantic[]{PERMIT, DENY};
      }
   }

   public static enum TransportGuarantee {
      NONE,
      CONFIDENTIAL;

      // $VF: synthetic method
      private static ServletSecurity.TransportGuarantee[] $values() {
         return new ServletSecurity.TransportGuarantee[]{NONE, CONFIDENTIAL};
      }
   }
}
