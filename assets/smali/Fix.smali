.class public Lcom/mkfix/Fix;
.super Ljava/lang/Object;
.source "Fix.java"

# Android 16 calls the new default method
#   ServiceConnection.onServiceConnected(ComponentName, IBinder, IBinderSession).
# Old Unity JNIBridge proxies forward every call to C#, which only implements the
# 2-argument version and throws NoSuchMethodError. Remap 3-arg -> 2-arg.

.method public static fixMethod(Ljava/lang/reflect/Method;[Ljava/lang/Object;)Ljava/lang/reflect/Method;
    .locals 4
    :try_start
    if-eqz p1, :keep
    array-length v0, p1
    const/4 v1, 0x3
    if-ne v0, v1, :keep
    invoke-virtual {p0}, Ljava/lang/reflect/Method;->getName()Ljava/lang/String;
    move-result-object v0
    const-string v1, "onServiceConnected"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :keep
    const/4 v0, 0x2
    new-array v0, v0, [Ljava/lang/Class;
    const/4 v2, 0x0
    const-class v3, Landroid/content/ComponentName;
    aput-object v3, v0, v2
    const/4 v2, 0x1
    const-class v3, Landroid/os/IBinder;
    aput-object v3, v0, v2
    const-class v2, Landroid/content/ServiceConnection;
    invoke-virtual {v2, v1, v0}, Ljava/lang/Class;->getMethod(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;
    move-result-object v0
    return-object v0
    :try_end
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :catch
    :keep
    return-object p0
    :catch
    move-exception v0
    return-object p0
.end method

.method public static fixArgs([Ljava/lang/Object;)[Ljava/lang/Object;
    .locals 4
    const/4 v0, 0x2
    new-array v0, v0, [Ljava/lang/Object;
    const/4 v1, 0x0
    aget-object v2, p0, v1
    aput-object v2, v0, v1
    const/4 v1, 0x1
    aget-object v2, p0, v1
    aput-object v2, v0, v1
    return-object v0
.end method
