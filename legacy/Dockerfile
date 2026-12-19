FROM debian:bookworm-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends gnucobol3 python3 \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /core
COPY copybooks/ copybooks/
COPY src/ src/
RUN mkdir -p bin \
 && cobc -x -I copybooks -o bin/TRFCHK src/TRFCHK.cbl \
 && cobc -x -I copybooks -o bin/STMTGEN src/STMTGEN.cbl

# Usage: docker run IMAGE TRFCHK <input file> <output file>
#        docker run IMAGE SERVE
COPY scripts/run-program.sh scripts/serve.py /core/
EXPOSE 8080
ENTRYPOINT ["/core/run-program.sh"]
