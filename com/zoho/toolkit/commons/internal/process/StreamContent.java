package com.zoho.toolkit.commons.internal.process;

import java.util.List;

public interface StreamContent {
   List<String> inputContent();

   List<String> errorContent();
}
