package javax.servlet.http;

public enum MappingMatch {
   CONTEXT_ROOT,
   DEFAULT,
   EXACT,
   EXTENSION,
   PATH;

   // $VF: synthetic method
   private static MappingMatch[] $values() {
      return new MappingMatch[]{CONTEXT_ROOT, DEFAULT, EXACT, EXTENSION, PATH};
   }
}
