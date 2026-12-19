FROM debian:bookworm-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends gnucobol3 \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /core
COPY copybooks/ copybooks/
COPY src/ src/
RUN mkdir -p bin \
 && cobc -x -I copybooks -o bin/TRFCHK src/TRFCHK.cbl \
 && cobc -x -I copybooks -o bin/STMTGEN src/STMTGEN.cbl

# Usage: docker run IMAGE TRFCHK <input file> <output file>
COPY scripts/run-program.sh /core/run-program.sh
ENTRYPOINT ["/core/run-program.sh"]
