import subprocess

try:
    cmd = ["adb", "-s", "RF8T31E6J1J", "exec-out", "run-as", "com.speedreader.app", "cat", "databases/speedreader_db"]
    result = subprocess.run(cmd, stdout=subprocess.PIPE)
    with open('v5_db.sqlite', 'wb') as f:
        f.write(result.stdout)
    print('Pulled successfully, size:', len(result.stdout))
except Exception as e:
    print('Error:', e)
