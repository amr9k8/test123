package com.adventnet.tools.update.installer;

import java.nio.file.Path;
import java.util.List;

public interface PatchesCompatibilityVerifier {
   void verifyPatch(Path var1);

   boolean isHotSwappablePatch(Path var1);

   List<String> getPatchesOrdered(Path var1, List<String> var2);
}
