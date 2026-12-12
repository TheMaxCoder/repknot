"""Opt-in HTTP check for the isolated Android data test APK, never the app."""
from contextlib import contextmanager
import socketserver
import subprocess
import threading
import unittest

from transport import REST, TransportTest, service


def adb(*args, timeout=15):
    return subprocess.run(['adb', '-s', 'emulator-5554', *args], check=True,
                          stdout=subprocess.PIPE, text=True, timeout=timeout).stdout.strip()


@contextmanager
def relay(pid, port):
    # The emulator maps 10.0.2.2 to host loopback. Never expose the database
    # or bind an API listener to a public interface.
    class Forward(socketserver.BaseRequestHandler):
        def handle(self):
            subprocess.run(['podman', 'unshare', 'nsenter', '-t', pid, '-n', 'socat',
                            '-T', '10', 'STDIO', f'TCP4:127.0.0.1:{port}'],
                           stdin=self.request, stdout=self.request, timeout=15, check=True)

    with socketserver.ThreadingTCPServer(('127.0.0.1', 0), Forward) as server:
        thread = threading.Thread(target=server.serve_forever)
        thread.start()
        try:
            yield str(server.server_address[1])
        finally:
            server.shutdown()
            thread.join()


class AndroidDeliveryTest(TransportTest):
    def test_receiver(self):
        self.assertEqual('Repknot_API36', adb('emu', 'avd', 'name').splitlines()[0])
        with self.stack() as (db, rest, sql), service(db, REST, rest):
            self.ready(3000, '/')
            with relay(self.pid, 9999) as auth, relay(self.pid, 3000) as api:
                result = adb('shell', 'am', 'instrument', '-w', '-e', 'class',
                             'com.repknot.data.CoachTransportTest', '-e', 'authPort', auth,
                             '-e', 'apiPort', api, 'com.repknot.data.test/androidx.test.runner.AndroidJUnitRunner',
                             timeout=75)
                if 'OK (1 test)' not in result:
                    locations = [line.strip() for line in result.splitlines() if 'CoachTransportTest.kt:' in line]
                    self.fail('Instrumentation did not pass: ' + ', '.join(locations))
                self.assertEqual('1', sql('select count(*) from coach_inbox where withdrawn and frame is null'))
                self.assertEqual('2', sql('select count(*) from workout_sessions'))


if __name__ == '__main__':
    unittest.main(verbosity=2)
