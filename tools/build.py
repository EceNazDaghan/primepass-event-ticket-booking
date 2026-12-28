"""Build/test the Java 17 application using only Python's standard library and a JDK."""
from pathlib import Path
import argparse
import os
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]


def jdk():
    candidates = []
    if os.environ.get('JAVA_HOME'):
        candidates.append(Path(os.environ['JAVA_HOME']) / 'bin')
    if shutil.which('javac'):
        candidates.append(Path(shutil.which('javac')).parent)
    if os.name == 'nt':
        candidates.append(Path(os.environ.get('ProgramFiles', 'C:/Program Files')) / 'Apache NetBeans/jdk/bin')
    suffix = '.exe' if os.name == 'nt' else ''
    for candidate in candidates:
        if all((candidate / (name + suffix)).is_file() for name in ('java', 'javac', 'jar')):
            result = subprocess.run([str(candidate / ('javac' + suffix)), '-version'], capture_output=True, text=True, check=True)
            match = re.search(r'javac (\d+)', result.stdout + result.stderr)
            if match and int(match.group(1)) >= 17:
                return {name: str(candidate / (name + suffix)) for name in ('java', 'javac', 'jar')}
    raise SystemExit('JDK 17 or newer is required. Set JAVA_HOME to the JDK directory or add its bin directory to PATH.')


def run(args):
    print('Running ' + Path(args[0]).name, flush=True)
    subprocess.run(args, cwd=ROOT, check=True)


def prepare(name):
    target = ROOT / 'build' / name
    # Clean only this tool's generated class directories, never user data.
    if target.is_symlink() or not target.resolve().is_relative_to(ROOT / 'build'):
        raise SystemExit('Refusing unsafe build directory: ' + str(target))
    if target.exists():
        shutil.rmtree(target)
    target.mkdir(parents=True)
    return target


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=['build', 'test', 'gui-test', 'all', 'run'], nargs='?', default='all')
    args = parser.parse_args()
    tools = jdk()
    classes = prepare('classes')
    run([tools['javac'], '--release', '17', '-encoding', 'UTF-8', '-Xlint:all', '-Werror',
         '-d', str(classes), *map(str, sorted((ROOT / 'src').rglob('*.java')))])
    if args.command in ('all', 'test', 'gui-test'):
        tests = prepare('test-classes')
        run([tools['javac'], '--release', '17', '-encoding', 'UTF-8', '-Xlint:all', '-Werror',
             '-cp', str(classes), '-d', str(tests), *map(str, sorted((ROOT / 'tests').rglob('*.java')))])
        cp = os.pathsep.join(map(str, [tests, classes]))
        test_class = 'primepass.SwingSmokeTests' if args.command == 'gui-test' else 'primepass.PrimePassTests'
        run([tools['java'], '-Djava.awt.headless=' + ('false' if args.command == 'gui-test' else 'true'), '-cp', cp, test_class])
    if args.command in ('build', 'all', 'run'):
        dist = ROOT / 'dist'
        dist.mkdir(exist_ok=True)
        run([tools['jar'], '--create', '--file', str(dist / 'PrimePass.jar'), '--main-class', 'primepass.Main', '-C', str(classes), '.'])
        print('Built dist/PrimePass.jar', flush=True)
    if args.command == 'run':
        run([tools['java'], '-jar', str(ROOT / 'dist/PrimePass.jar')])


if __name__ == '__main__':
    try:
        main()
    except subprocess.CalledProcessError as error:
        raise SystemExit(error.returncode)
