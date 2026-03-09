package javax.servlet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import javax.servlet.annotation.HttpMethodConstraint;
import javax.servlet.annotation.ServletSecurity;

public class ServletSecurityElement extends HttpConstraintElement {
   private final Map<String, HttpMethodConstraintElement> methodConstraints = new HashMap<>();

   public ServletSecurityElement() {
   }

   public ServletSecurityElement(HttpConstraintElement httpConstraintElement) {
      this(httpConstraintElement, null);
   }

   public ServletSecurityElement(Collection<HttpMethodConstraintElement> httpMethodConstraints) {
      this.addHttpMethodConstraints(httpMethodConstraints);
   }

   public ServletSecurityElement(HttpConstraintElement httpConstraintElement, Collection<HttpMethodConstraintElement> httpMethodConstraints) {
      super(httpConstraintElement.getEmptyRoleSemantic(), httpConstraintElement.getTransportGuarantee(), httpConstraintElement.getRolesAllowed());
      this.addHttpMethodConstraints(httpMethodConstraints);
   }

   public ServletSecurityElement(ServletSecurity annotation) {
      this(new HttpConstraintElement(annotation.value().value(), annotation.value().transportGuarantee(), annotation.value().rolesAllowed()));
      List<HttpMethodConstraintElement> l = new ArrayList<>();
      HttpMethodConstraint[] constraints = annotation.httpMethodConstraints();
      if (constraints != null) {
         for (HttpMethodConstraint constraint : constraints) {
            HttpMethodConstraintElement e = new HttpMethodConstraintElement(
               constraint.value(), new HttpConstraintElement(constraint.emptyRoleSemantic(), constraint.transportGuarantee(), constraint.rolesAllowed())
            );
            l.add(e);
         }
      }

      this.addHttpMethodConstraints(l);
   }

   public Collection<HttpMethodConstraintElement> getHttpMethodConstraints() {
      Collection<HttpMethodConstraintElement> result = new HashSet<>(this.methodConstraints.values());
      return result;
   }

   public Collection<String> getMethodNames() {
      Collection<String> result = new HashSet<>(this.methodConstraints.keySet());
      return result;
   }

   private void addHttpMethodConstraints(Collection<HttpMethodConstraintElement> httpMethodConstraints) {
      if (httpMethodConstraints != null) {
         for (HttpMethodConstraintElement constraint : httpMethodConstraints) {
            String method = constraint.getMethodName();
            if (this.methodConstraints.containsKey(method)) {
               throw new IllegalArgumentException("Duplicate method name: " + method);
            }

            this.methodConstraints.put(method, constraint);
         }
      }
   }
}
