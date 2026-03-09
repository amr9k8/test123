package com.adventnet.rss.core;

import java.io.IOException;
import java.io.InputStream;

public interface RssParserIF {
   ChannelIF parse(InputStream var1) throws IOException, ParseException;
}
