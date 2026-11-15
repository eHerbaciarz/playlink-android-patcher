.class public Lcom/mkfix/Perm;
.super Ljava/lang/Object;
.source "Perm.java"

# Used when targetSdk is raised from <23: runtime permissions are no longer granted
# at install time, so ask once for everything the manifest requests
# (normal permissions are granted silently, only dangerous ones show a dialog).

.method public static ask(Landroid/app/Activity;)V
    .locals 4
    :try_start
    sget v0, Landroid/os/Build$VERSION;->SDK_INT:I
    const/16 v1, 0x17
    if-lt v0, v1, :done
    invoke-virtual {p0}, Landroid/app/Activity;->getPackageManager()Landroid/content/pm/PackageManager;
    move-result-object v0
    invoke-virtual {p0}, Landroid/app/Activity;->getPackageName()Ljava/lang/String;
    move-result-object v1
    const/16 v2, 0x1000
    invoke-virtual {v0, v1, v2}, Landroid/content/pm/PackageManager;->getPackageInfo(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;
    move-result-object v0
    iget-object v0, v0, Landroid/content/pm/PackageInfo;->requestedPermissions:[Ljava/lang/String;
    if-eqz v0, :done
    array-length v1, v0
    if-eqz v1, :done
    const/16 v1, 0x4d2
    invoke-virtual {p0, v0, v1}, Landroid/app/Activity;->requestPermissions([Ljava/lang/String;I)V
    :try_end
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :catch
    :done
    return-void
    :catch
    move-exception v0
    return-void
.end method
