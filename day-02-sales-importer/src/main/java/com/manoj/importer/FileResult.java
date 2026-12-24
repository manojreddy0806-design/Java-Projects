package com.manoj.importer;

/** The last message sent for each file. "Failed" means the file could not be read to the end. */
public record FileResult(String file, int accepted, int rejected, boolean failed) implements ImportMessage {
}
