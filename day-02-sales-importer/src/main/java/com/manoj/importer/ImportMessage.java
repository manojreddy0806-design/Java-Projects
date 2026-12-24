package com.manoj.importer;

/** Anything a reader can put on the queue: a sale, or the news that a file is finished. */
public sealed interface ImportMessage permits Sale, FileResult {
}
