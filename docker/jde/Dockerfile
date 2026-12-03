FROM ubuntu:trusty
RUN dpkg --add-architecture i386 && apt-get update && apt-get install -y --no-install-recommends openjdk-6-jdk p7zip-full unzip file cabextract wine1.6 wine1.6-i386
COPY preverify.sh /usr/local/bin/preverify
RUN chmod 755 /usr/local/bin/preverify
