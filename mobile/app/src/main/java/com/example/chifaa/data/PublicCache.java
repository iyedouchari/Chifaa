package com.example.chifaa.data;

import androidx.room.*;
import androidx.annotation.NonNull;

@Database(entities={PublicCache.Entry.class}, version=1, exportSchema=false)
public abstract class PublicCache extends RoomDatabase {
    @Entity(tableName="public_documents")
    public static class Entry {
        @PrimaryKey @NonNull public String bucket = "";
        @NonNull public String payload = "";
    }
    @Dao public interface Documents {
        @Query("SELECT payload FROM public_documents WHERE bucket=:bucket") String read(String bucket);
        @Insert(onConflict=OnConflictStrategy.REPLACE) void put(Entry entry);
    }
    public abstract Documents documents();
}