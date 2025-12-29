import zlib
import base64
import struct
import time
import os
import re

# Logic derived from CSecurity and SoftwareKey forensic analysis
LICENSE_DURATION = 86400000  # 24 hours (ms)
MAX_CLOCK_DIFF = 3600000    # 1 hour (ms)
CLASS_NAME = "com.eoos.gm.tis2web.sas.common.system.LCI"

def generate_lci_blob():
    """Constructs the Java LCI Serialization stream with current timestamp."""
    timestamp_ms = int(time.time() * 1000)
    
    # Prefix and Class Descriptor for com.eoos.gm.tis2web.sas.common.system.LCI
    header = bytes.fromhex("aced000573720029")
    class_name = CLASS_NAME.encode('ascii')
    serial_flags = bytes.fromhex("0000000000000001020003")
    
    # Field definitions (licenseDuration, maxClockDiff, serverTimestamp)
    # Java Serialization format uses 'J' for Long (8 bytes)
    fields = (
        b'J' + struct.pack(">H", 15) + b"licenseDuration" +
        b'J' + struct.pack(">H", 12) + b"maxClockDiff" +
        b'J' + struct.pack(">H", 15) + b"serverTimestamp" +
        bytes.fromhex("7870") # End of class block
    )
    
    # Data values (Big Endian)
    values = (
        struct.pack(">q", LICENSE_DURATION) +
        struct.pack(">q", MAX_CLOCK_DIFF) +
        struct.pack(">q", timestamp_ms)
    )
    
    # Compress and Base64 encode exactly as GlobalTIS expects
    compressed = zlib.compress(header + class_name + serial_flags + fields + values)
    return base64.b64encode(compressed).decode()

def generate_sas_jnlp(template_path, output_path):
    if not os.path.exists(template_path):
        print(f"Error: Template {template_path} not found.")
        return
    with open(template_path, 'r') as f:
        content = f.read()
    
    # Inject the fresh LCI token
    new_lci = generate_lci_blob()
    new_content = re.sub(r'(<property name="lci" value=")([^"]+)(")', rf'\1{new_lci}\3', content)
    
    with open(output_path, 'w') as f:
        f.write(new_content)
    
    print(f"[*] Fresh standalone JNLP generated: {output_path}")
    print(f"[*] Valid until: {time.ctime(time.time() + (LICENSE_DURATION/1000))}")
    print(f"\nLaunch command:\njavaws \"{output_path}\"")

if __name__ == "__main__":
    current_dir = os.path.dirname(os.path.abspath(__file__))
    tpl = os.path.join(current_dir, "JNLP FILE", "download (20).jnlp")
    out = os.path.join(current_dir, "launch_sas_standalone.jnlp")
    generate_sas_jnlp(tpl, out)
